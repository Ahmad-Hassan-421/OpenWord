# Third-Party Data Processors Disclosure (SDPRG 06.13)

Matches actual dependencies in `backend/package.json` and `android/gradle/libs.versions.toml` as of v3.1.0.

| Provider | Purpose | Data Shared | Notes |
|---|---|---|---|
| **Hostinger** | Node.js API hosting | API requests, IP address, transient memory | Production URL `https://openword.umarazam.com` |
| **Neon (PostgreSQL)** | Primary relational database | Account, profile, progress, community posts, audit logs | Encrypted at rest / TLS in transit |
| **Neon Object Storage (S3)** | Profile avatar image storage | Cropped JPEG/PNG/WebP avatar files | Deleted on replace or hard delete |
| **Brevo** | Transactional emails (welcome, OTP reset, security alerts, streak reminders) | Recipient email, display name, message content | No marketing lists; one-click unsubscribe on reminders |
| **Google Firebase Cloud Messaging (FCM)** | Push notification delivery | FCM device token, notification title/body | No sensitive personal content in payloads |
| **GitHub Releases** | Hosting signed Android APK updates | Anonymous HTTP download requests (no PII sent) | Public repository releases |

**Not used:** No advertising SDKs, no third-party analytics trackers, no AI APIs at runtime, no payment processors.
