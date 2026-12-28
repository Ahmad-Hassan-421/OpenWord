# OpenWord Architecture

## Overview
OpenWord is a two-tier platform consisting of a native Android client (Kotlin + Jetpack Compose) and a stateless Node.js 22 (Fastify 5) API backed by Neon PostgreSQL and S3-compatible object storage.

```mermaid
flowchart LR
  App["Android App (Kotlin / Compose)"]
  API["Fastify API (Hostinger / Node 22)"]
  DB["Neon PostgreSQL"]
  S3["Neon Object Storage (S3)"]
  Brevo["Brevo Email API"]
  FCM["Firebase Cloud Messaging"]
  GH["GitHub Releases (APK Updates)"]

  App -->|"HTTPS + Bearer JWT / Refresh"| API
  App -->|"Local Lesson Packs (gzip JSON)"| App
  API --> DB
  API --> S3
  API --> Brevo
  API --> FCM
  API --> GH
```

## Android Client (`android/`)
- **Pattern:** Unidirectional StateFlow MVVM (`OpenWordViewModel`, `GameViewModel`).
- **UI:** Jetpack Compose Material 3 (`ui/screen`, `ui/components`, `ui/theme`, `ui/art`). Supports Dark, Light, and System themes (`ThemePreference`) and RTL layouts (Urdu).
- **Navigation:** Type-safe `@Serializable` routes (`AppRoute`) via Navigation Compose.
- **Networking (`core/network/`):** Retrofit + OkHttp with:
  - `ApiClient`: header injection (`X-App-Version`, `X-App-Platform`, `X-Supports-Refresh`, `X-Device-Label`), debug-only redacted logging, single-flight refresh `Authenticator`.
  - `RetryInterceptor`: exponential backoff + jitter for GET/HEAD or `Idempotency-Key` requests.
  - `ConnectivityObserver`: live `ConnectivityManager` reachability stream.
- **Storage (`core/storage/` & `core/course/`):**
  - `EncryptedSharedPreferences` (Android Keystore AES-256) for JWT/refresh/FCM tokens.
  - Plain `openword_preferences` for non-sensitive UI settings (theme, sound, haptics).
  - Gzipped JSON lesson packs (10 chapters/pack, LRU-capped at 6 packs) in `filesDir/lesson_packs`.

## Backend API (`backend/`)
- **Entry:** `server.js` (CommonJS-safe, no top-level await for Hostinger) → `src/app.js`.
- **Cross-cutting middleware:** Request-ID generation, security headers, strict CORS allow-list, `/api/v1` rewrite alias, sliding-window rate limiter with `Retry-After`, centralized error envelope.
- **Routes (`src/routes/`):** `health`, `auth`, `curriculum`, `lessons`, `enrollments`, `profile`, `admin`, `service`, `game`, `community`.
- **Database (`src/db.js`, `src/schema*.js`):** Additive, idempotent schema migrations guarded by advisory lock and recorded in `schema_migrations`; `REPEATABLE READ` transactions with retries and 15 s `statement_timeout`.
- **Static Course (`course/`):** Pre-built binary course packs from Tatoeba & Wiktionary (`course-src/`), zero AI runtime dependency.
- **Services (`src/services/`):** `audit`, `avatars`, `avatarStorage`, `appRelease`, `dataRetention`, `email` (Brevo), `push` (FCM HTTP v1), `streak`, `streakReminders`.

## Key Architecture Decisions (ADRs)
- **ADR-001 (Static Course):** Replaced runtime AI lesson generation with precompiled binary course packs for instant loads, zero token cost, and offline caching.
- **ADR-002 (Backward-Compatible Refresh Tokens):** Clients sending `X-Supports-Refresh: 1` get short-lived 1h access tokens + 30d rotating refresh tokens; older v3.0.0 clients continue to work seamlessly with 30d session-backed JWTs.
- **ADR-003 (Additive Migrations Only):** Server startup runs idempotent `CREATE TABLE IF NOT EXISTS` / `ADD COLUMN IF NOT EXISTS` statements so deploys never drop or rewrite user data.
