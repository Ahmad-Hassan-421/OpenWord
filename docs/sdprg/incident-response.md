# Incident Response Procedures (SDPRG 10.05)

## Severity Levels
| Severity | Example | Target Response |
|---|---|---|
| **SEV-1 (Critical)** | Complete API outage, data breach, leaked production secret | Immediate (< 15 min) |
| **SEV-2 (High)** | Login/lesson save broken, mass crashes on latest APK | < 1 hour |
| **SEV-3 (Medium)** | Email/push delivery delayed, non-critical UI bug | < 1 business day |
| **SEV-4 (Low)** | Minor visual/copy glitch | Next planned release |

## Detection Sources
- Uptime monitor on `https://openword.umarazam.com/ready` and `/health`
- GitHub Actions CI/CD & security scan failures
- Support inquiries via Settings → Contact us
- User reports / crash reports (once Crashlytics/Sentry is enabled)

## Standard Runbooks
1. **API Down:** Check Hostinger Node.js status & logs → check Neon DB status → hit `/health` → restart or roll back deployment.
2. **Bad Release:** Halt rollout (remove `latest` on GitHub Release / revert PR) → set `MAINTENANCE_MODE=true` if data integrity at risk → ship patch release.
3. **Leaked Secret:** Rotate secret immediately in provider console → update Hostinger & GitHub secrets → revoke sessions if `JWT_SECRET` leaked → do NOT rewrite shared Git history without owner approval.
4. **Data Breach:** Preserve audit logs (`audit_logs`) → revoke compromised sessions/tokens → isolate affected systems → assess scope & notify owner/legal counsel for disclosure obligations.

## Post-Mortem Template
- **Incident Summary & Date**
- **Timeline (UTC)**
- **Root Cause**
- **Impact (users/duration)**
- **Action Items & Owners**
