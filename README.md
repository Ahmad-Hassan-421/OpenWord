# OpenWord — Multi-Language Learning App

OpenWord is a dark-themed native **Android** language-learning platform (**Kotlin + Jetpack Compose Material 3**) powered by a **Node.js (Fastify) backend** hosted on **Hostinger**, **Neon PostgreSQL**, **Brevo Transactional Email**, and **Firebase Cloud Messaging (FCM)**.

---

## Key Features
- **10 Languages:** English, Spanish, French, Japanese, German, Korean, Italian, Mandarin Chinese, Portuguese, and Urdu (full RTL layout support + transliteration toggles).
- **Ready-made Course:** All lessons are stored with the backend (`backend/course`) and built without any AI service. The app fetches 10 levels at a time. Every difficulty offers 500 levels, except Korean (213) and Urdu (59) so far.
- **10 Lessons per Level:** new words, sentences with them, grammar, more words, more sentences, listening, reading or a story, speaking, review and a checkpoint.
- **Atlas the Night Explorer:** the mascot greets, listens, encourages and celebrates throughout the app.
- **Avatars, Gifts & Achievements:** a puzzle piece per new lesson (9 make an avatar), an avatar editor, gift boxes and 32 achievements in five rarities.
- **Leagues & Community:** weekly groups of 15 in seven leagues from Bronze to Diamond, and a public feed with posts and likes.
- **Daily Streak & Reminders:** a missed day resets the streak; Brevo emails and FCM pushes remind learners once a day.
- **Accounts & Admin:** BCrypt + JWT sessions, password reset by emailed code, difficulty change approvals, and an **In-App Updater** that installs GitHub Releases.

## Documentation
- [Architecture](docs/architecture.md) · [Developer Onboarding](docs/onboarding.md) · [Contributing](CONTRIBUTING.md)
- [User Manual](docs/user-manual.md) · [Quick Reference](docs/quick-reference.md) · [Changelog](CHANGELOG.md)
- [OpenAPI Spec](docs/api/openapi.yaml)
- **SDPRG Compliance:** [Tracker (188 concepts)](docs/sdprg/COMPLIANCE.md) · [Final Report](docs/sdprg/FINAL-REPORT.md) · [Security](docs/sdprg/security.md) · [Caching](docs/sdprg/caching.md) · [Data Retention](docs/sdprg/data-retention.md) · [Third Parties](docs/sdprg/third-parties.md) · [Testing Checklists](docs/sdprg/testing/checklists.md)

## Course Sources
- Example sentences and translations: [Tatoeba](https://tatoeba.org), [CC BY 2.0 FR](https://creativecommons.org/licenses/by/2.0/fr/).
- Word meanings and forms: [Wiktionary](https://www.wiktionary.org) by way of [kaikki.org](https://kaikki.org), [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/).

Sentences were selected, shortened and arranged for this course. `backend/course-src` holds the hand-written parts and the tools that build `backend/course`.

---

## Local Development Setup

### 1. Backend (`/backend`)
1. Copy `backend/.env.example` to `backend/.env` and fill in your credentials:
   - `DATABASE_URL` (Neon PostgreSQL connection string)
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

To deploy a new version, open the website in hPanel and upload a zip of `backend` without `node_modules`, `.env`, `test` and `course-src`, or connect this GitHub repository there to deploy on every push.

Hostinger loads `server.js` with `require()`, so no file may use a top-level `await`.

Set these **Environment Variables** for the website in hPanel. Hostinger sets the port itself.

| Key | Value |
|-----|-------|
| `APP_NAME` | `OpenWord` |
| `APP_ENV` | `production` |
| `ENABLE_INTERNAL_CRON` | `true` |
| `DATABASE_URL` | Your Neon PostgreSQL URI |
| `PUBLIC_URL` | `https://openword.umarazam.com`, used in the addresses of avatars |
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
