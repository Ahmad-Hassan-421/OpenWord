import cors from '@fastify/cors';
import multipart from '@fastify/multipart';
import Fastify from 'fastify';
import { LessonGenerator } from './curriculum/generator.js';
import { Database, isDatabaseError } from './db.js';
import { OpenWordError, errorBody, forbidden, unauthorized } from './errors.js';
import { log } from './log.js';
import { adminRoutes } from './routes/admin.js';
import { authRoutes } from './routes/auth.js';
import { curriculumRoutes } from './routes/curriculum.js';
import { enrollmentRoutes } from './routes/enrollments.js';
import { healthRoutes } from './routes/health.js';
import { lessonRoutes } from './routes/lessons.js';
import { profileRoutes } from './routes/profile.js';
import { serviceRoutes } from './routes/service.js';
import { SlidingWindowRateLimiter, createJwtService } from './security.js';
import { AvatarStorage } from './services/avatarStorage.js';
import { EmailService } from './services/email.js';
import { GeminiClient } from './services/gemini.js';
import { PushService } from './services/push.js';
import { sendStreakReminders } from './services/streakReminders.js';
import { inBackground } from './util.js';

const MAX_BODY_BYTES = 3 * 1024 * 1024;
const REMINDER_INTERVAL_MS = 6 * 60 * 60_000;
const MINUTE = 60_000;

const RATE_LIMITS = {
  '/api/auth/login': { bucket: 'login', max: 20, windowMs: 5 * MINUTE },
  '/api/auth/signup': { bucket: 'signup', max: 12, windowMs: 15 * MINUTE },
  '/api/auth/forgot-password/request-otp': { bucket: 'otp_req', max: 6, windowMs: 15 * MINUTE },
  '/api/auth/forgot-password/verify-otp': { bucket: 'otp_ver', max: 12, windowMs: 15 * MINUTE },
};
const AI_LIMIT = { bucket: 'ai', max: 60, windowMs: MINUTE };

function rateLimitFor(path) {
  const usesAi =
    path.startsWith('/api/lessons/') || path === '/api/ai/explain' || path === '/api/curriculum/extend';
  return usesAi ? AI_LIMIT : RATE_LIMITS[path];
}

function toClientError(error) {
  if (error instanceof OpenWordError) return error;
  if (isDatabaseError(error)) {
    return new OpenWordError(500, 'DATABASE_ERROR', 'Database error occurred. Please retry in a moment.');
  }
  if (error.statusCode >= 400 && error.statusCode < 500) {
    return new OpenWordError(error.statusCode, 'invalid_request', error.message);
  }
  return new OpenWordError(500, 'INTERNAL_SERVER_ERROR', 'Unexpected server error');
}

function addRateLimits(app) {
  const limiter = new SlidingWindowRateLimiter();
  app.addHook('onRequest', async (request) => {
    const limit = rateLimitFor(request.url.split('?')[0]);
    if (!limit) return;
    // The web server adds the real address at the end. Anything before it was sent by the client.
    const client = request.headers['x-forwarded-for']?.split(',').at(-1).trim() || request.ip;
    if (!limiter.allow(`${limit.bucket}:${client}`, limit.max, limit.windowMs)) {
      throw new OpenWordError(429, 'rate_limited', 'Too many requests. Please wait a moment and try again.');
    }
  });
}

/** The app sends some requests with a JSON content type and no body, which Fastify rejects by default. */
function acceptEmptyJson(app) {
  const parseJson = app.getDefaultJsonParser('error', 'error');
  app.removeContentTypeParser('application/json');
  app.addContentTypeParser('application/json', { parseAs: 'string' }, (request, body, done) => {
    if (body.trim() === '') done(null, undefined);
    else parseJson(request, body, done);
  });
}

/** Builds the API without starting to listen. Closing it also closes the database connections. */
export async function buildApp(config) {
  const db = new Database(config);
  const jwt = createJwtService(config);
  const email = new EmailService(config, db);
  const push = new PushService(config, db);
  const background = (task) =>
    inBackground(task, (error) => log.warn(`Background task failed: ${error.message}`));

  const findSessionUser = async (request) => {
    const token = /^Bearer\s+(.+)$/i.exec(request.headers.authorization ?? '')?.[1];
    const claims = token && jwt.verifySessionToken(token.trim());
    if (!claims) return null;
    const user = await db.one('SELECT 1 FROM users WHERE id = $1 AND deleted_at IS NULL', [claims.userId]);
    return user ? claims : null;
  };
  const requireSession = async (request) => {
    const claims = await findSessionUser(request);
    if (!claims) throw unauthorized('unauthorized', 'Missing or invalid session token.');
    request.userId = claims.userId;
    request.isAdmin = claims.role?.toLowerCase() === 'admin';
  };
  const requireAdmin = async (request) => {
    if (!request.isAdmin) throw forbidden('forbidden', 'Admin access required.');
  };

  const context = {
    config,
    db,
    jwt,
    email,
    push,
    background,
    findSessionUser,
    avatars: new AvatarStorage(config),
    lessons: new LessonGenerator(new GeminiClient(config), db),
    runStreakReminders: () => sendStreakReminders({ db, email, push }),
    session: { onRequest: requireSession },
    admin: { onRequest: [requireSession, requireAdmin] },
  };

  const app = Fastify({ bodyLimit: MAX_BODY_BYTES });
  app.decorateRequest('userId', null);
  app.decorateRequest('isAdmin', false);
  acceptEmptyJson(app);
  addRateLimits(app);
  await app.register(cors, {
    methods: ['GET', 'HEAD', 'POST', 'PUT', 'PATCH', 'DELETE', 'OPTIONS'],
    allowedHeaders: ['Authorization', 'Content-Type'],
  });
  await app.register(multipart, { limits: { fileSize: MAX_BODY_BYTES } });

  app.setErrorHandler((error, request, reply) => {
    const clientError = toClientError(error);
    if (clientError.status === 500) log.error(`${request.method} ${request.routeOptions.url} failed.`, error);
    reply.code(clientError.status).send(errorBody(clientError));
  });
  app.setNotFoundHandler((request, reply) => {
    reply.code(404).send(errorBody({ code: 'not_found', message: 'Not found' }));
  });

  for (const register of [
    healthRoutes,
    authRoutes,
    curriculumRoutes,
    lessonRoutes,
    enrollmentRoutes,
    profileRoutes,
    adminRoutes,
    serviceRoutes,
  ]) {
    register(app, context);
  }

  const reminders = config.enableInternalCron
    ? setInterval(() => background(context.runStreakReminders), REMINDER_INTERVAL_MS)
    : null;
  app.addHook('onClose', async () => {
    clearInterval(reminders);
    await db.close();
  });

  background(() => db.init());
  return app;
}
