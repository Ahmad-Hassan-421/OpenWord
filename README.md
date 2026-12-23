# OpenWord — AI-Powered Multi-Language Learning Platform

OpenWord is a dark-themed native **Android** language-learning platform (**Kotlin + Jetpack Compose Material 3**) powered by a **Node.js (Fastify) backend** hosted on **Hostinger**, **Neon PostgreSQL**, **Google Gemini AI**, **Brevo Transactional Email**, and **Firebase Cloud Messaging (FCM)**.

---

## Key Features
- **10 Simultaneous Languages:** English, Spanish, French, Japanese, German, Korean, Italian, Mandarin Chinese, Portuguese, and Urdu (full RTL layout support + transliteration toggles).
- **500+ Adaptive Levels & Mandatory 5+1 Grammar Loop:** Every 6th Level (`6, 12, 18, ..., 498, 504...`) is a dedicated Grammar Mastery level; each Level contains **3 Sections × 5 Lessons (15 Lessons)**.
- **Post-500 Infinite AI Expansion:** Completing Level 500 (and 600, 700...) offers +100 Gemini-generated escalating levels or adding another language.
- **Duolingo-Style Interactive Player:** Word bank builder, multiple choice, pair matching, cloze grammar drills, normal & `0.55x` Snail TTS listening, `SpeechRecognizer` speaking with fallback, free typing, mini-dialogues, mistake requeue loop, word-by-word meanings, per-question non-spoiler guides, and **Explain with AI**.
- **Strict Daily Streak Engine & Reminders:** Missed days reset streak to `0`; daily Brevo email + FCM push reminders prevent duplicate dispatches via `email_logs`.
- **Auth, Onboarding & Admin Panel:** BCrypt + JWT session persistence, Brevo Welcome & 6-digit OTP password reset, unique `@username`, forward-only admin difficulty approvals, and GitHub Releases **In-App Updater** inside Settings.

---

## Local Development Setup

### 1. Backend (`/backend`)
1. Copy `backend/.env.example` to `backend/.env` and fill in your credentials:
   - `DATABASE_URL` (Neon PostgreSQL connection string)
   - `GEMINI_API_KEY` & `GEMINI_MODEL` (`gemini-3.5-flash-lite`)
   - `BREVO_API_KEY`, `BREVO_SENDER_EMAIL`, `BREVO_SENDER_NAME`
   - `JWT_SECRET`, `CRON_SECRET`, `ADMIN_EMAIL`
   - `FIREBASE_SERVICE_ACCOUNT_BASE64` (Base64-encoded Firebase service account JSON)
2. Install and start the server (Node.js 22 or newer):
   ```powershell
   cd backend
   npm install
   npm start
   ```
3. Verify health & Neon schema:
   ```powershell
   Invoke-RestMethod http://localhost:8080/health
   ```
4. Run the tests. They start their own temporary PostgreSQL and never use the database in `.env`:
   ```powershell
   npm test
   ```

### 2. Android (`/android`)
1. Copy `android/local.properties.example` to `android/local.properties`, ensure `sdk.dir` points to your Android SDK, and set `API_BASE_URL`:
   - Emulator -> `http://10.0.2.2:8080`
   - Physical Phone (LAN) -> `http://<PC_LAN_IP>:8080`
   - Live server -> `https://openword.umarazam.com`
2. *(Optional for client FCM push)* Place your Firebase `google-services.json` inside `android/app/google-services.json`.
3. Build or open `/android` in Android Studio:
   ```powershell
   cd android
   .\gradlew.bat assembleDebug --no-daemon
   ```

---

## Hostinger Deployment

The API runs as a **Node.js app** on Hostinger at **https://openword.umarazam.com**.

| Build setting | Value |
|-----|-------|
| Framework | Fastify |
| Node.js version | 22 |
| Root directory | `backend` when deploying from GitHub, empty when uploading a zip of the `backend` files |
| Entry file | `server.js` |
| Build command | none |

To deploy a new version, open the website in hPanel and upload a zip of `backend` without `node_modules`, `.env` and `test`, or connect this GitHub repository there to deploy on every push.

Hostinger loads `server.js` with `require()`, so no file may use a top-level `await`.

Set these **Environment Variables** for the website in hPanel. Hostinger sets the port itself.

| Key | Value |
|-----|-------|
| `APP_NAME` | `OpenWord` |
| `APP_ENV` | `production` |
| `ENABLE_INTERNAL_CRON` | `true` |
| `DATABASE_URL` | Your Neon PostgreSQL URI |
| `GEMINI_API_KEY` | Your Google Gemini API key |
| `GEMINI_MODEL` | `gemini-3.5-flash-lite` |
| `BREVO_API_KEY` | Your Brevo API key |
| `BREVO_SENDER_EMAIL` | Your verified Brevo sender email |
| `BREVO_SENDER_NAME` | `OpenWord` |
| `JWT_SECRET` | Strong 64-char hex secret |
| `CRON_SECRET` | Strong 64-char hex secret |
| `ADMIN_EMAIL` | Your admin account email |
| `FIREBASE_SERVICE_ACCOUNT_BASE64` | Base64-encoded Firebase Admin JSON |
| `AWS_ENDPOINT_URL_S3` | Neon Object Storage S3 endpoint URL |
| `AWS_ACCESS_KEY_ID` | Neon Object Storage access key ID |
| `AWS_SECRET_ACCESS_KEY` | Neon Object Storage secret key |
| `AWS_REGION` | Region in the S3 endpoint, such as `us-east-2` |
| `AVATAR_BUCKET_NAME` | `uploads` |

After a deploy, check `https://openword.umarazam.com/health`. It answers `200` with `"database":"connected"` when everything works, so an uptime monitor can use it too.

---

## GitHub Actions (In-App Updates, Persistent Signing & Daily Streak Cron)
1. **Repository Secrets:**
   - `CRON_SECRET` = same `CRON_SECRET` configured on Hostinger
   - `GOOGLE_SERVICES_JSON_BASE64` *(optional)* = Base64-encoded `google-services.json`
   - `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` — consistent release signing secrets so every GitHub Release updates smoothly in-place without package signature conflicts.

### Generate a Persistent Release Keystore (1 Minute)
Run once on your machine (never commit the `.jks` file):
```powershell
keytool -genkeypair -v -keystore openword-release.jks -alias openword -keyalg RSA -keysize 2048 -validity 10000
[Convert]::ToBase64String([IO.File]::ReadAllBytes("openword-release.jks")) | Set-Clipboard
```
Paste the copied Base64 string into `ANDROID_KEYSTORE_BASE64`, and set `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` (`openword`), and `ANDROID_KEY_PASSWORD` in **GitHub Repository Settings → Secrets and variables → Actions**.

2. The server address is set in the three workflow files as `https://openword.umarazam.com`.
3. Pushing to `android/**`, tagging `v*`, or manually dispatching **OpenWord Android Release & In-App Update** publishes a signed GitHub Release with the `.apk` asset, which users can install directly from **Settings → App Updates** inside OpenWord.
