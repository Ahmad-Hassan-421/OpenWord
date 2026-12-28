# Data Retention Policy (SDPRG 06.06)

Enforced automatically by `backend/src/services/dataRetention.js` (invoked daily via `/api/cron/streak-reminders` and the internal cron interval when `ENABLE_INTERNAL_CRON=true`).

| Data Category | Retention Period | Enforcement |
|---|---|---|
| Active user accounts & learning progress | Until user requests deletion | Hard delete cascades immediately (`ON DELETE CASCADE`) |
| Password reset OTP records | 7 days past expiration | Automated `DELETE FROM password_reset_otps` |
| Idempotency keys | 24 hours (`expires_at`) | Automated `DELETE FROM idempotency_keys` |
| Expired / revoked device sessions | 30 days after expiry/revocation | Automated `DELETE FROM user_sessions` |
| Failed login attempt counters | 7 days since last failure | Automated `DELETE FROM login_attempts` |
| Email delivery logs | 365 days | Automated `DELETE FROM email_logs` |
| Read in-app notifications | 90 days | Automated `DELETE FROM in_app_notifications` |
| Uploaded avatars | Replaced immediately / purged on account delete | S3 `DELETE` via `AvatarStorage.deleteQuietly()` |
| Audit logs | Retain per compliance requirement (default 365+ days; owner to confirm) | Append-only; PII minimized |
| Backups (Neon PITR) | Managed by Neon plan retention | Owner verifies in Neon console |
