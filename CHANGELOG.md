# Changelog

All notable changes to OpenWord are documented in this file.
Format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and [Semantic Versioning](https://semver.org/).

## [3.2.0] - 2026-12-28

### Added
- **Robot Atlas Mascot:** Redesigned Atlas matching the robot character sheet (white helmet, glossy dark visor, glowing cyan eyes/mouth, headphones with pulsing waveform, navy hoodie with cyan drawstrings & hands tucked in pockets on Home by default, backpack, sneakers) with 15 smooth animated moods (`IDLE`, `HELLO`, `WELCOME`, `CELEBRATE`, `THINK`, `LISTEN`, `CHEER`, `SAD`, `SLEEP`, `TALK`, `MAD`, `ANGRY`, `EXCITED`, `STRIDE`, `PROUD`).
- **Android Home Screen Streak Widget:** Shows streak count, daily progress, 7-day flame strip (yellow lit vs gray missed), and animated Robot Atlas that shifts from happy → impatient → mad → angry as midnight approaches.
- **Smart Notifications:** Fun rotating progress nudges every ~3.5 hours (24 unique messages), routine-miss study-window detection (after 3+ days), and a 2-hour streak-risk warning with a live native backwards countdown timer — all featuring Robot Atlas + app logo.
- **Liquid Glass Sliding Lens Navbar:** Floating dark dock with translucent frosted-glass capsule, velocity-based horizontal stretch, vertical white-to-transparent specular rim, and icon magnification (`1.0f → 1.15f`) across the 5 existing tabs.
- **More Stories, Achievements & Quests:** 6 brand-new multilingual stories across all 10 languages (26 total), 2–3 distinct stories assigned per chapter in lessons 5, 7, and 9; 12 new achievements (44 total); 4 daily quests.
- **Update Broadcast:** Added `POST /api/cron/announce-update` and `.github/workflows/announce-update.yml` to notify all users 5–10 minutes after launch (v3.2.0 includes all prior updates).

### Changed
- **Sign-up Password Validation:** Compact pill chips in a wrapped row (gray default, green when met, red if submitted missing) with no checkboxes.
- **Calm Lesson-Only Sounds:** Replaced harsh click sound with soft smooth marimba `sfx_tap.wav` / `sfx_pop.wav` and silenced all non-lesson buttons.
- **Inside-Lesson UI/UX:** Elevated glass header with step counter (`3/10`), mood-tinted gradient backdrop, color-coded exercise-type pills, and smoother 3D spring transitions.
- **Home Hero & Stat Chips:** Lively gradient hero card with Robot Atlas in hoodie pockets, course progress bar, animated flickering streak flame, and sparkling XP pills.

## [3.1.0] - 2026-12-28

### Added
- **Security & Session Hardening:**
  - Rotating refresh token sessions (`POST /api/auth/refresh`) with token-family reuse detection and revocation on logout, password change, and password reset.
  - Active Devices management (`GET /api/auth/sessions`, `DELETE /api/auth/sessions/:sessionId`) in Settings.
  - Brute-force login lockout after 5 failed attempts with temporary cooldown, audit logging, and security alert emails.
  - Append-only `audit_logs` table and RBAC-protected `GET /api/admin/audit-logs`.
  - Fastify security headers (`X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy`, `Permissions-Policy`, `CSP`, `HSTS` in prod, `X-Request-Id`).
  - Explicit CORS allow-list (`CORS_ALLOWED_ORIGINS`) and `/api/v1/*` versioned route alias.
  - HMAC-SHA-256 verified email bounce/complaint webhook (`POST /api/webhooks/email`) and `email_suppressions` list.
  - Android `network_security_config.xml`, `data_extraction_rules.xml`, `backup_rules.xml`, `allowBackup="false"`, `enableOnBackInvokedCallback="true"`, `SecureScreenEffect` (`FLAG_SECURE` on sensitive dialogs/screens), and advisory `DeviceSecurityCheck`.
- **Privacy & Notifications:**
  - Machine-readable personal data export (`POST /api/profile/data-export`) with password verification and audit logging.
  - Notification preferences (`GET/PUT /api/profile/preferences`) and consent history (`user_consents`).
  - One-click email unsubscribe (`GET/POST /api/unsubscribe`) with `List-Unsubscribe` and `List-Unsubscribe-Post` headers.
  - In-app Notification Center (`GET /api/notifications`, `POST /api/notifications/:id/read`, `POST /api/notifications/read-all`).
  - 4 dedicated Android notification channels (`openword_streaks`, `openword_updates`, `openword_security`, `openword_community`).
  - Automated data retention cleanup (`backend/src/services/dataRetention.js`).
  - Plain-text fallback and security alert email templates in Brevo service.
- **UI/UX & Reliability:**
  - Appearance selector (**Dark / Light / System** themes) and **Haptic Feedback** toggle in Settings.
  - Global `OfflineBanner` powered by `ConnectivityObserver` (`ConnectivityManager`).
  - Branded `MaintenanceScreen`, `ForceUpdateScreen`, `NotFoundRouteScreen`, `ScrollToTopFab`, and `AppDropdown`.
  - Fuzzy search bar in Achievements (`Formatters.fuzzyMatches`).
  - OkHttp `RetryInterceptor` with exponential backoff + jitter and `Idempotency-Key` support on `POST /api/lessons/complete`.
  - Remote app config endpoint (`GET /api/app/config`) for maintenance mode, minimum supported version, and feature flags.
  - Readiness endpoint (`GET /ready`) and DB `statement_timeout` + slow-query warning logging.
- **Testing, CI/CD & Documentation:**
  - New backend test suite (`backend/test/sdprg.test.js` — 50/50 tests passing).
  - New Android unit tests (`SdprgUtilsTest.kt`).
  - `.github/dependabot.yml`, `.github/workflows/security-scan.yml` (`npm audit` + Gitleaks), `.github/pull_request_template.md`, `.nvmrc`, and R8 mapping archival in release CI.
  - Complete SDPRG documentation suite (`docs/sdprg/`, `docs/legal/`, `docs/api/openapi.yaml`, `docs/architecture.md`, `docs/onboarding.md`, `docs/user-manual.md`, `docs/quick-reference.md`, `CONTRIBUTING.md`).

### Changed
- Login now returns a generic `invalid_credentials` error for both unknown email and wrong password to prevent account enumeration (SDPRG 05.16).
- `HttpLoggingInterceptor` on Android is now enabled only in debug builds with `Authorization` header redaction.
- Backend logs switched to structured JSON with automatic PII/secret redaction.
- Removed outdated "AI-Powered" tagline from transactional email footer.
- `/health` hides `missingEnvKeys` and `missingObjectStorageKeys` when `APP_ENV=production`.
- Android version bumped from `3.0.0` (versionCode `10`) to `3.1.0` (versionCode `11`); backend bumped to `3.1.0`.

## [3.0.0] - 2026-12-24
- New static course (10 lessons per level across 10 languages), Atlas mascot, avatar puzzles & editor, weekly leagues, community feed, 32 achievements, and gift boxes.

## [2.3.0] - 2026-12
- Daily quests, updated trail controls, safer lessons, and in-app update prompt.

## [2.2.0] - 2026-12
- Migrated backend to Node.js (Fastify) hosted on Hostinger with Neon PostgreSQL.
