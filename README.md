# OpenWord — AI-Powered Multi-Language Learning Platform

OpenWord is a dark-themed native **Android** language-learning platform (**Kotlin + Jetpack Compose Material 3**) powered by a **Kotlin Ktor backend**, **Neon PostgreSQL**, **Google Gemini AI**, **Brevo Transactional Email**, and **Firebase Cloud Messaging (FCM)**.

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
   - `GEMINI_API_KEY` & `GEMINI_MODEL` (`gemini-2.5-flash`)
   - `BREVO_API_KEY`, `BREVO_SENDER_EMAIL`, `BREVO_SENDER_NAME`
   - `JWT_SECRET`, `CRON_SECRET`, `ADMIN_EMAIL`
   - `FIREBASE_SERVICE_ACCOUNT_BASE64` (Base64-encoded Firebase service account JSON)
2. Run the Ktor server:
   ```powershell
   cd backend
   .\gradlew.bat run --no-daemon
   ```
3. Verify health & Neon schema:
   ```powershell
   Invoke-RestMethod http://localhost:8080/health
   ```

### 2. Android (`/android`)
1. Copy `android/local.properties.example` to `android/local.properties`, ensure `sdk.dir` points to your Android SDK, and set `API_BASE_URL`:
   - Emulator -> `http://10.0.2.2:8080`
   - Physical Phone (LAN) -> `http://<PC_LAN_IP>:8080`
   - Production Render -> `https://your-openword-api.onrender.com`
2. *(Optional for client FCM push)* Place your Firebase `google-services.json` inside `android/app/google-services.json`.
3. Build or open `/android` in Android Studio:
   ```powershell
   cd android
   .\gradlew.bat assembleDebug --no-daemon
   ```

---

## Render Deployment & Environment Variables

Deploy using `render.yaml` (or create a **Web Service** -> Docker -> `backend/Dockerfile`, Health Check Path: `/health`).

Add these **Environment Variables** in Render Dashboard:
| Key | Value |
|-----|-------|
| `APP_NAME` | `OpenWord` |
| `PORT` | `8080` |
| `APP_ENV` | `production` |
| `ENABLE_INTERNAL_CRON` | `true` |
| `DATABASE_URL` | Your Neon PostgreSQL URI |
| `GEMINI_API_KEY` | Your Google Gemini API key |
| `GEMINI_MODEL` | `gemini-2.5-flash` |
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
| `AWS_REGION` | `us-east-1` |
| `AVATAR_BUCKET_NAME` | `uploads` |

---

## UptimeRobot Configuration (Keep Render Awake & Monitored)
1. Create a free monitor in **UptimeRobot**:
   - **Monitor Type:** `HTTP(s)`
   - **Friendly Name:** `OpenWord API Health`
   - **URL:** `https://<your-render-service>.onrender.com/health`
   - **Monitoring Interval:** `5 minutes`
   - **HTTP Method:** `HEAD` (supported on UptimeRobot Free plan) or `GET` — both `/` and `/health` handle `HEAD` and `GET` requests.

---

## GitHub Actions (In-App Updates, Persistent Signing & Daily Streak Cron)
1. **Repository Variable:** `API_BASE_URL` = `https://<your-render-service>.onrender.com`
2. **Repository Secrets:**
   - `BACKEND_URL` = `https://<your-render-service>.onrender.com`
   - `CRON_SECRET` = same `CRON_SECRET` configured on Render
   - `GOOGLE_SERVICES_JSON_BASE64` *(optional)* = Base64-encoded `google-services.json`
   - `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` — consistent release signing secrets so every GitHub Release updates smoothly in-place without package signature conflicts.

### Generate a Persistent Release Keystore (1 Minute)
Run once on your machine (never commit the `.jks` file):
```powershell
keytool -genkeypair -v -keystore openword-release.jks -alias openword -keyalg RSA -keysize 2048 -validity 10000
[Convert]::ToBase64String([IO.File]::ReadAllBytes("openword-release.jks")) | Set-Clipboard
```
Paste the copied Base64 string into `ANDROID_KEYSTORE_BASE64`, and set `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` (`openword`), and `ANDROID_KEY_PASSWORD` in **GitHub Repository Settings → Secrets and variables → Actions**.

3. Pushing to `android/**`, tagging `v*`, or manually dispatching **OpenWord Android Release & In-App Update** publishes a signed GitHub Release with the `.apk` asset, which users can install directly from **Settings → App Updates** inside OpenWord.
