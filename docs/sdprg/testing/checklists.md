# SDPRG Testing & QA Checklists (Section 09)

## Automated Suites (Run in CI)
- **Backend (`cd backend && npm test`):** Unit, API, curriculum, game, server boot, and SDPRG security/privacy tests (`test/**/*.test.js`, 50 tests).
- **Android (`cd android && ./gradlew lintDebug testDebugUnitTest assembleDebug`):** Lint analysis, Kotlin unit tests (including `SdprgUtilsTest.kt`), debug APK assembly.
- **Security Scan (`.github/workflows/security-scan.yml`):** `npm audit --audit-level=high` + Gitleaks secret scanning.

## Regression Checklist (09.10)
- [ ] Sign up with privacy policy check → onboarding → Home trail loads
- [ ] Sign in returns generic `invalid_credentials` on wrong password or unknown email
- [ ] 5 failed logins trigger temporary lockout (`429`)
- [ ] Forgot password OTP request → verify → reset revokes other active sessions
- [ ] Offline banner appears in airplane mode; cached lesson packs still play
- [ ] Complete lesson awards XP once even when retried (`Idempotency-Key`)
- [ ] Achievements fuzzy search matches typos (e.g. "accont") and accents
- [ ] Dark / Light / System themes apply cleanly across Settings, Home, Profile
- [ ] Notification Center & Preferences save and persist
- [ ] Active Devices lists current device and revokes other sessions
- [ ] Download My Data exports valid JSON after password confirmation
- [ ] Soft delete & hard delete account flows work and clear local session
- [ ] Community post create, like, report, block, delete work cleanly
- [ ] Admin panel RBAC denies non-admins (`403`)

## Device & OS Compatibility Matrix (09.15, 09.16)
- **Supported:** Android 8.0 (API 26) through Android 15 (API 35)
- **Pre-release test targets:** Small phone (320–360 dp, Android 10), Mid-range phone (Android 13/14), Large phone / Tablet (landscape + portrait, Android 15), RTL locale (Urdu).

## Responsiveness & Accessibility Checklist (09.08, 09.09)
- [ ] No text clipping/overflow at 200% font scale and 320 dp width
- [ ] TalkBack reads all interactive buttons, icons, tabs, and error/offline banners
- [ ] Minimum 48×48 dp touch targets on interactive elements
- [ ] Contrast ≥ 4.5:1 in both Dark and Light themes

## Lifecycle, Background, Offline & Interruptions (09.17, 09.19, 09.22, 09.23)
- [ ] Background/resume mid-lesson preserves current exercise queue
- [ ] "Don't keep activities" (process death) restores auth session & roadmap
- [ ] Rotation does not lose form input or crash
- [ ] Incoming call / notification / audio focus loss pauses TTS cleanly
- [ ] Airplane-mode toggle triggers `OfflineBanner` and recovers when back online
- [ ] Fresh install, v3.0.0 → v3.1.0 upgrade, and reinstall preserve expected behavior (09.21)

## Permission States (09.20)
- [ ] Notifications (`POST_NOTIFICATIONS` Android 13+): granted, denied, permanently denied → settings link
- [ ] Microphone (`RECORD_AUDIO`): granted, denied, permanently denied → graceful fallback
- [ ] Photo Picker: Android 13+ picker + legacy storage fallback

## Battery, Memory & Profiling (09.18)
- [ ] Profile Home → Lesson → Community → Avatars loop in Android Studio Memory Profiler (no growing heap)
- [ ] Confirm zero background polling loops or wakelocks when app is backgrounded
- [ ] Capture cold startup time via `adb shell am start -W` (target < 2s on mid-range device)

## Manual Security Testing Notes (09.05)
- [ ] Run MobSF static scan on release APK before major store releases
- [ ] Run OWASP ZAP baseline scan against **staging** API (never production without approval)
