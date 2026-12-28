import { log } from '../log.js';

/**
 * Enforces the retention schedule defined in docs/sdprg/data-retention.md.
 * Safe to invoke periodically from the internal cron runner.
 */
export async function runDataRetentionCleanup(db) {
  const results = {};
  const statements = [
    ['expired_otps', "DELETE FROM password_reset_otps WHERE expires_at < now() - interval '7 days'"],
    ['expired_idempotency', 'DELETE FROM idempotency_keys WHERE expires_at < now()'],
    [
      'expired_sessions',
      "DELETE FROM user_sessions WHERE (expires_at < now() - interval '30 days') OR (revoked_at IS NOT NULL AND revoked_at < now() - interval '30 days')",
    ],
    ['stale_login_attempts', "DELETE FROM login_attempts WHERE last_failed_at < now() - interval '7 days'"],
    ['old_email_logs', "DELETE FROM email_logs WHERE created_at < now() - interval '365 days'"],
    ['old_read_notifications', "DELETE FROM in_app_notifications WHERE read_at IS NOT NULL AND created_at < now() - interval '90 days'"],
  ];

  for (const [key, sql] of statements) {
    try {
      const deleted = await db.query(`${sql} RETURNING 1`);
      results[key] = deleted.length;
    } catch (error) {
      log.warn(`Retention cleanup step failed: ${key}`, error);
      results[key] = -1;
    }
  }
  log.info('Data retention cleanup finished.', results);
  return results;
}
