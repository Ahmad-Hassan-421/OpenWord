import { createHash, timingSafeEqual } from 'node:crypto';
import { OpenWordError, badRequest, unauthorized } from '../errors.js';
import { bodyParser } from '../requests.js';
import { text } from '../schemaTypes.js';
import { isValidEmail } from '../security.js';
import { createReleaseChecker } from '../services/appRelease.js';

const parseContact = bodyParser({ name: text(), email: text(), subject: text(), message: text() });
const parseFcmToken = bodyParser({ fcmToken: text() });

const digest = (value) => createHash('sha256').update(value).digest();
const isSameSecret = (a, b) => timingSafeEqual(digest(a), digest(b));

function requireLength(value, min, max, code, message) {
  const trimmed = value.trim();
  if (trimmed.length < min || trimmed.length > max) throw badRequest(code, message);
  return trimmed;
}

/** Support, notifications, the scheduled job and the app's update check. */
export function serviceRoutes(
  app,
  { config, db, email: mailer, push, background, session, findSessionUser, runStreakReminders },
) {
  const latestRelease = createReleaseChecker();
  app.get('/api/app/latest-release', () => latestRelease());

  app.get('/api/support/info', () => ({
    supportEmail: config.adminEmail || config.brevoSenderEmail,
    appName: config.appName,
  }));

  app.post('/api/support/contact', async (request, reply) => {
    const body = parseContact(request);
    const name = requireLength(body.name, 2, 80, 'invalid_name', 'Please enter your name (2–80 chars).');
    const email = body.email.trim();
    if (!isValidEmail(email)) throw badRequest('invalid_email', 'Please enter a valid email address.');
    const subject = requireLength(
      body.subject,
      3,
      140,
      'invalid_subject',
      'Please enter a short subject (3–140 chars).',
    );
    const message = requireLength(
      body.message,
      10,
      3000,
      'invalid_message',
      'Message must be 10–3000 characters.',
    );

    const userId = (await findSessionUser(request))?.userId ?? null;
    await db.query(
      `INSERT INTO support_messages (id, user_id, name, email, subject, message)
       VALUES (gen_random_uuid(), $1, $2, $3, $4, $5)`,
      [userId, name, email, subject, message],
    );
    background(() =>
      mailer.sendSupportMessage(userId, { senderName: name, senderEmail: email, subject, message }),
    );
    reply.code(201);
    return {
      success: true,
      message: "Your message has been sent to our support team. We'll reply via email soon.",
    };
  });

  app.get('/api/notifications/status', () => ({ firebaseAdminReady: push.isReady() }));

  app.post('/api/notifications/fcm-token', session, async (request) => {
    const token = parseFcmToken(request).fcmToken.trim();
    if (!token) throw badRequest('invalid_token', 'FCM token is blank');
    await db.query('UPDATE users SET fcm_token = $2, updated_at = now() WHERE id = $1', [
      request.userId,
      token,
    ]);
    return { success: true, message: 'FCM device token registered.' };
  });

  app.post('/api/cron/streak-reminders', async (request) => {
    if (!config.cronSecret) {
      throw new OpenWordError(503, 'cron_unconfigured', 'CRON_SECRET is not configured.');
    }
    if (!isSameSecret(request.headers.authorization ?? '', `Bearer ${config.cronSecret}`)) {
      throw unauthorized('unauthorized', 'Invalid CRON_SECRET bearer token.');
    }
    return runStreakReminders();
  });
}
