# Disaster Recovery Plan (SDPRG 08.13)

## Targets (Owner to confirm)
- **RPO (max data loss):** 24 hours (daily backups) or minutes (Neon PITR if enabled on plan).
- **RTO (max downtime):** 2 hours.

## Backups
- **Database:** Neon PostgreSQL automated backups / Point-in-Time Recovery (verify plan tier & retention in Neon Console).
- **Object Storage:** Neon Object Storage (`uploads` bucket) for user-uploaded avatars.
- **Course Content:** Version-controlled directly in `backend/course/` (reproducible from `backend/course-src/`).
- **Android Keystore:** Backed up securely offline + GitHub Actions secret (`ANDROID_KEYSTORE_BASE64`).

## Recovery Procedure
1. **Database outage / corruption:** Restore Neon branch from PITR or latest backup, update `DATABASE_URL` in Hostinger hPanel if connection endpoint changes, restart Node.js app, verify `GET /ready`.
2. **Backend deployment failure:** Roll back to previous Git commit/zip in Hostinger hPanel and restart app. Migrations are additive-only so rollback never drops data.
3. **Bad Android release:** Publish a patched release or delete/un-latest the broken GitHub Release tag; optionally set `MIN_SUPPORTED_APP_VERSION` or `MAINTENANCE_MODE=true` in Hostinger env to protect users immediately.
4. **Secret compromise:** Immediately rotate affected secret in provider console (Neon/Brevo/Firebase), update Hostinger/GitHub secrets, revoke active sessions (`UPDATE user_sessions SET revoked_at = now()`), and notify affected users if needed.

## Test Schedule
Perform a staging restore drill quarterly and record date + elapsed time here.
