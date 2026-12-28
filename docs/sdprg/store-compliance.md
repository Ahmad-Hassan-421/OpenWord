# Google Play Store Compliance Checklist (SDPRG 08.20)

> OpenWord currently distributes via signed GitHub Releases (in-app updater). Use this checklist if publishing to Google Play.

- [x] `compileSdk = 35` and `targetSdk = 35`
- [x] `android:allowBackup="false"` and `data_extraction_rules.xml`
- [x] HTTPS enforced (`network_security_config.xml`)
- [x] In-app permanent account deletion (`Settings → Leaving → Delete account`)
- [x] In-app Privacy Policy screen + Draft web documents (`docs/legal/`)
- [x] Personal data export (`POST /api/profile/data-export`)
- [x] Community UGC moderation (report button, auto-hide at 3 reports, block user, delete own post)
- [x] Release obfuscation & resource shrinking enabled (R8)
- [ ] **Owner Action:** Upload **AAB** (`bundleRelease`) signed with Play App Signing upload key
- [ ] **Owner Action:** Complete Google Play Data Safety form using `docs/sdprg/third-parties.md`
- [ ] **Owner Action:** Host public web URLs for Privacy Policy and Account Deletion (`docs/legal/`)
- [ ] **Owner Action:** Remove `REQUEST_INSTALL_PACKAGES` permission for Play Store flavor (Play policy restricts self-update APKs on Play builds)
- [ ] **Owner Action:** Create dedicated reviewer demo account credentials in Play Console
- [ ] **Owner Action:** Configure staged rollout (5% → 20% → 50% → 100%)
