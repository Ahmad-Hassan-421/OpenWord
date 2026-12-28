import { createHash, timingSafeEqual } from 'node:crypto';
import { OpenWordError, badRequest, unauthorized } from '../errors.js';
import { bodyParser, requireUuid, toInt } from '../requests.js';
import { text } from '../schemaTypes.js';
import { isValidEmail, verifyHmacSignature } from '../security.js';
import { createReleaseChecker } from '../services/appRelease.js';
import { clamp } from '../util.js';

const parseContact = bodyParser({ name: text(), email: text(), subject: text(), message: text() });
const parseFcmToken = bodyParser({ fcmToken: text() });
const parseEmailWebhook = bodyParser({ email: text(''), event: text('') });

const digest = (value) => createHash('sha256').update(value).digest();
const isSameSecret = (a, b) => timingSafeEqual(digest(a), digest(b));

function requireLength(value, min, max, code, message) {
  const trimmed = value.trim();
  if (trimmed.length < min || trimmed.length > max) throw badRequest(code, message);
  return trimmed;
}

/** Support, notifications, remote app config, webhooks, unsubscribe, scheduled job and update check. */
export function serviceRoutes(
  app,
  { config, db, jwt, email: mailer, push, background, session, findSessionUser, runStreakReminders, runRetentionCleanup },
) {
  const latestRelease = createReleaseChecker();
  app.get('/api/app/latest-release', () => latestRelease());

  /** Centralized remote app config, feature flags & minimum supported version (04.06, 08.12, 08.23). */
  app.get('/api/app/config', async () => {
    const release = await latestRelease().catch(() => null);
    return {
      minSupportedVersion: config.minSupportedAppVersion,
      latestVersion: release?.hasRelease ? release.latestVersion : null,
      maintenanceMode: Boolean(config.maintenanceMode),
      maintenanceMessage: config.maintenanceMessage,
      featureFlags: config.featureFlags,
    };
  });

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
    if (!token || token.length > 4096) throw badRequest('invalid_token', 'FCM token is invalid.');
    await db.query('UPDATE users SET fcm_token = $2, updated_at = now() WHERE id = $1', [
      request.userId,
      token,
    ]);
    return { success: true, message: 'FCM device token registered.' };
  });

  app.delete('/api/notifications/fcm-token', session, async (request) => {
    await db.query('UPDATE users SET fcm_token = NULL, updated_at = now() WHERE id = $1', [request.userId]);
    return { success: true, message: 'FCM device token removed.' };
  });

  /** In-app notification center (SDPRG 07.12). */
  app.get('/api/notifications', session, async (request) => {
    const limit = clamp(toInt(request.query.limit) ?? 20, 1, 50);
    const offset = Math.max(toInt(request.query.offset) ?? 0, 0);
    const [items, unread] = await Promise.all([
      db.query(
        `SELECT id, category, title, body, deep_link AS "deepLink", read_at AS "readAt", created_at AS "createdAt"
         FROM in_app_notifications WHERE user_id = $1
         ORDER BY created_at DESC LIMIT $2 OFFSET $3::bigint`,
        [request.userId, limit + 1, offset],
      ),
      db.one('SELECT COUNT(*)::int AS count FROM in_app_notifications WHERE user_id = $1 AND read_at IS NULL', [
        request.userId,
      ]),
    ]);
    return {
      items: items.slice(0, limit),
      hasMore: items.length > limit,
      unreadCount: unread?.count ?? 0,
    };
  });

  app.post('/api/notifications/:id/read', session, async (request) => {
    const id = requireUuid(request.params.id, 'Invalid notification ID');
    await db.query(
      'UPDATE in_app_notifications SET read_at = COALESCE(read_at, now()) WHERE id = $1 AND user_id = $2',
      [id, request.userId],
    );
    return { success: true };
  });

  app.post('/api/notifications/read-all', session, async (request) => {
    await db.query(
      'UPDATE in_app_notifications SET read_at = now() WHERE user_id = $1 AND read_at IS NULL',
      [request.userId],
    );
    return { success: true };
  });

  /** One-click unsubscribe for non-essential reminder emails (SDPRG 07.06). */
  const handleUnsubscribe = async (request) => {
    const token = String(request.query?.token ?? request.body?.token ?? '').trim();
    const claims = jwt.verifyUnsubscribeToken(token);
    if (!claims) throw unauthorized('invalid_token', 'This unsubscribe link is invalid or expired.');
    await db.query(
      `INSERT INTO notification_preferences (user_id, streak_emails, product_emails, updated_at)
       VALUES ($1, false, false, now())
       ON CONFLICT (user_id) DO UPDATE SET streak_emails = false, product_emails = false, updated_at = now()`,
      [claims.userId],
    );
    return { success: true, message: 'You have been unsubscribed from OpenWord reminder emails.' };
  };
  app.get('/api/unsubscribe', handleUnsubscribe);
  app.post('/api/unsubscribe', handleUnsubscribe);

  /** HMAC-SHA-256 verified email bounce/complaint webhook (SDPRG 05.25, 07.11). */
  app.post('/api/webhooks/email', async (request) => {
    if (!config.emailWebhookSecret) {
      throw new OpenWordError(503, 'webhook_unconfigured', 'EMAIL_WEBHOOK_SECRET is not configured.');
    }
    const signature = request.headers['x-openword-signature'] ?? request.headers['x-webhook-signature'] ?? '';
    const rawBody = JSON.stringify(request.body ?? {});
    if (!verifyHmacSignature(rawBody, signature, config.emailWebhookSecret)) {
      throw unauthorized('invalid_signature', 'Invalid webhook signature.');
    }
    const payload = parseEmailWebhook(request);
    const event = payload.event.trim().toLowerCase();
    const email = payload.email.trim().toLowerCase();
    if (isValidEmail(email) && (event === 'hard_bounce' || event === 'spam' || event === 'complaint')) {
      await db.query(
        `INSERT INTO email_suppressions (email, reason, source)
         VALUES ($1, $2, 'webhook')
         ON CONFLICT (email) DO UPDATE SET reason = EXCLUDED.reason`,
        [email, event],
      );
    }
    return { received: true };
  });

  app.post('/api/cron/streak-reminders', async (request) => {
    if (!config.cronSecret) {
      throw new OpenWordError(503, 'cron_unconfigured', 'CRON_SECRET is not configured.');
    }
    if (!isSameSecret(request.headers.authorization ?? '', `Bearer ${config.cronSecret}`)) {
      throw unauthorized('unauthorized', 'Invalid CRON_SECRET bearer token.');
    }
    const reminders = await runStreakReminders();
    const retention = runRetentionCleanup ? await runRetentionCleanup() : null;
    return { ...reminders, retention };
  });

  /** Sends an app update push & in-app notification to all active users (CRON_SECRET protected). */
  app.post('/api/cron/announce-update', async (request) => {
    if (!config.cronSecret) {
      throw new OpenWordError(503, 'cron_unconfigured', 'CRON_SECRET is not configured.');
    }
    if (!isSameSecret(request.headers.authorization ?? '', `Bearer ${config.cronSecret}`)) {
      throw unauthorized('unauthorized', 'Invalid CRON_SECRET bearer token.');
    }
    const version = String(request.body?.version ?? '3.2.0').trim().replace(/^v/i, '').slice(0, 20);
    const title = `OpenWord v${version} is live!`;
    const body =
      String(request.body?.message ?? '').trim().slice(0, 240) ||
      `Update now for the new Robot Atlas mascot, Liquid Glass navbar, home screen widget, more stories & achievements!`;

    const users = await db.query('SELECT id FROM users WHERE deleted_at IS NULL');
    let pushed = 0;
    for (const user of users) {
      await db
        .query(
          `INSERT INTO in_app_notifications (user_id, category, title, body, deep_link)
           VALUES ($1, 'update', $2, $3, 'settings')`,
          [user.id, title, body],
        )
        .catch(() => {});
      const ok = await push.sendToUser(user.id, title, body, {
        channelId: 'openword_updates',
        route: 'settings',
      });
      if (ok) pushed += 1;
    }
    return { success: true, version, usersNotified: users.length, pushSent: pushed };
  });
}
