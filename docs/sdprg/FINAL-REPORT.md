# SDPRG Mobile Compliance: Final Report

**App:** OpenWord (`com.openword.ap` / v3.1.0)  **Stack:** Kotlin + Jetpack Compose (Android API 26–35) & Node.js 22 Fastify + Neon PostgreSQL  **Branch:** `chore/sdprg-compliance`  **Date:** 2026-12-28

## 1. Summary
| Status | Count |
|---|---|
| Already correct | 45 |
| Fixed / improved | 48 |
| Newly implemented | 66 |
| Not applicable (justified) | 9 |
| Blocked: needs owner action | 20 |
| **Total** | **188** |

## 2. Critical findings (fix first)
1. **Unconditional HTTP logging on Android (`ApiClient.kt`):** `HttpLoggingInterceptor.Level.BASIC` ran in release builds without redacting `Authorization`. **Fixed:** gated behind `BuildConfig.DEBUG` and added `redactHeader("Authorization")` / `redactHeader("Cookie")`.
2. **Backup & plain-text token fallback (`AndroidManifest.xml`, `SessionStore.kt`):** `android:allowBackup="true"` allowed app data backups and `SessionStore` fell back to plain `SharedPreferences` if Keystore initialization failed. **Fixed:** set `android:allowBackup="false"`, added `data_extraction_rules.xml` & `backup_rules.xml`, and ensured tokens are stored exclusively in `EncryptedSharedPreferences`.
3. **Account enumeration on login (`backend/src/routes/auth.js`):** Login previously returned distinct errors (`email_not_found` vs `wrong_password`) and had no per-account lockout. **Fixed:** returns generic `invalid_credentials`, locks accounts for 15 minutes after 5 failed attempts (`429`), records audit logs, and triggers security alert emails.
4. **Static hardcoded JWT fallback secret (`backend/src/security.js`):** Replaced hardcoded fallback string with ephemeral `randomBytes(32)` (non-production only; production refuses to boot without ≥32-char `JWT_SECRET`).
5. **Missing API security headers, open CORS, and unrevoked 30d JWTs (`backend/src/app.js`, `auth.js`):** Added Fastify security headers (`nosniff`, `DENY`, `Referrer-Policy`, `CSP`, `HSTS`), explicit `CORS_ALLOWED_ORIGINS` allow-list, `/api/v1` alias, request IDs, rotating refresh tokens with family reuse detection, and revocation on logout/password reset/change.
6. **Bug caught during testing (`backend/src/app.js`, `profile.js`):** Object spread `{ ...clientError }` dropped non-enumerable `Error.message` from API error responses (fixed immediately and verified by tests). Also skipped `email_logs` insert on post-hard-delete confirmation emails to prevent FK constraint warnings.

## 3. Owner actions required
1. **Merge & Deploy Backend (Hostinger):** Merge `chore/sdprg-compliance` into `main` (or upload updated `backend/` zip) so Hostinger deploys v3.1.0 endpoints (`/ready`, `/api/app/config`, `/api/auth/refresh`, `/api/profile/data-export`, `/api/notifications`, `/api/unsubscribe`, `/api/webhooks/email`).
2. **Hostinger Environment Variables:** Set `EMAIL_WEBHOOK_SECRET`, `CORS_ALLOWED_ORIGINS`, and optional `MIN_SUPPORTED_APP_VERSION` / `FLAG_*` (see `docs/sdprg/secrets.md`).
3. **DNS Records (07.09):** Configure SPF, DKIM, and DMARC records for the Brevo sender domain per `docs/sdprg/email-dns.md`.
4. **Certificate Pinning (05.32):** Extract primary + backup SPKI SHA-256 pins for `openword.umarazam.com` and uncomment `<pin-set>` in `network_security_config.xml` (see `docs/sdprg/security.md`).
5. **Legal Review & Hosting (06.02–06.05, 06.08):** Review and fill bracketed placeholders in `docs/legal/` drafts and host public URLs for Privacy Policy and Account Deletion.
6. **Infrastructure / Monitoring (01.11, 05.23, 07.10, 08.03, 08.06, 08.08–08.10, 08.15–08.16):** Optional/recommended setup for Cloudflare/CDN, malware scanning (ClamAV/GuardDuty), Redis/BullMQ queue, dedicated staging env, Neon PITR verification, UptimeRobot/Better Stack on `/ready`, Sentry/Crashlytics DSN, SSL expiry alerts, and resource budgets.
7. **Deep Linking (02.25):** Deploy `/.well-known/assetlinks.json` on the web domain to enable verified Android App Links.
8. **GitHub Branch Protection (03.15):** Enable branch protection requiring PR reviews and passing CI on `main`.
9. **Play Store Submission (08.20–08.22):** If publishing to Google Play, follow `docs/sdprg/store-compliance.md` (AAB, Data Safety form, remove `REQUEST_INSTALL_PACKAGES` for Play flavor, demo reviewer account, staged rollout).
10. **Product / QA Decisions (07.02, 09.03, 09.11):** Decide whether to mandate signup email verification and add automated Maestro E2E / Compose screenshot testing in a follow-up PR.

## 4. Results by section
| Section | Already correct | Fixed / improved | Newly implemented | Not applicable | Blocked | Total |
|---|---|---|---|---|---|---|
| 01 Performance & Optimization | 8 | 6 | 2 | 1 | 1 | 18 |
| 02 UI/UX & Accessibility | 15 | 2 | 6 | 1 | 1 | 25 |
| 03 Code Quality & Architecture | 6 | 7 | 5 | 0 | 0 | 18 |
| 04 App Architecture & Data | 3 | 2 | 1 | 0 | 0 | 6 |
| 05 Security & Authentication | 7 | 9 | 12 | 5 | 2 | 35 |
| 06 Privacy & Legal | 0 | 3 | 9 | 1 | 0 | 13 |
| 07 Email & Notifications | 3 | 5 | 6 | 0 | 3 | 17 |
| 08 DevOps & Distribution | 2 | 7 | 4 | 0 | 11 | 24 |
| 09 Testing & QA | 1 | 6 | 13 | 1 | 2 | 23 |
| 10 Documentation & Maintenance | 0 | 1 | 8 | 0 | 0 | 9 |
| **Total** | **45** | **48** | **66** | **9** | **20** | **188** |

*(Exact per-concept evidence and changes for all 188 rows are recorded in [COMPLIANCE.md](COMPLIANCE.md).)*

## 5. Not applicable: justifications
- **01.06 Code splitting:** Single compact native Android APK without web target or large optional dynamic modules; R8 shrinks code.
- **02.17 Breadcrumb navigation:** Shallow mobile navigation (≤ 2 levels below tabs) with clear BackBar titles.
- **05.09 CSRF protection:** Pure `Authorization: Bearer` JWT auth with zero cookies and zero WebViews.
- **05.13 Secure HTTP-only cookies:** No HTTP cookies are set or read anywhere in the API or mobile app.
- **05.19 Multi-factor authentication:** Free consumer learning app with no payments, financial or health data (TOTP for admins noted in follow-ups).
- **05.24 SSRF protection:** Server never fetches user-supplied URLs.
- **05.30 Biometric authentication:** No financial, health, or sensitive vault data; standard password + encrypted session suffices.
- **06.01 Cookie consent management:** Native Android app only; zero cookies, ads, or analytics tracking SDKs.
- **09.07 Cross-browser testing:** Pure native Android app with no WebViews, hybrid screens, or web app in repo.

## 6. Verification
- **Backend tests (`cd backend && npm test`):** Before: **41 pass / 0 fail** → After: **50 pass / 0 fail** (isolated embedded PostgreSQL).
- **Backend dependency audit (`npm audit --audit-level=high`):** **0 vulnerabilities**.
- **Android (`lintDebug testDebugUnitTest assembleDebug`, JDK 21):** **PASS** — 0 lint errors, **25/25 unit tests passing**, debug APK built cleanly (`BUILD SUCCESSFUL`).
- **Main flows:** Backward-compatible v3.1.0 Android client gracefully handles both v3.0.0 and v3.1.0 backends (`refreshToken`, `/api/app/config`, `/api/notifications`, `/api/profile/data-export`, `/api/auth/sessions`).

## 7. New dependencies
- **Zero new runtime npm or Gradle dependencies added.** All SDPRG compliance controls were implemented cleanly with existing dependencies (`pg`, `jsonwebtoken`, `bcryptjs`, Node `crypto`, OkHttp, Retrofit, Compose Material 3, AndroidX Security).

## 8. Follow-ups
- Add optional TOTP MFA for admin accounts.
- Add Redis-backed rate limiter & BullMQ email queue when scaling beyond a single Node.js instance.
- Add Maestro E2E flows and Paparazzi/Roborazzi Compose golden tests in CI.
- Add Compose `Snackbar`/haptic integration across additional screens and multi-size tablet layouts.
- Optional Play Store flavor without `REQUEST_INSTALL_PACKAGES`.
