# Developer Onboarding

Welcome to OpenWord! Follow this guide to get running locally in under 15 minutes.

## Prerequisites
- **Node.js 22+** (see `.nvmrc`)
- **JDK 21** (Android Studio bundled JBR works cleanly; avoid JDK 24+ for Gradle 8.11.1)
- **Android Studio** with Android SDK 35

## 1. Clone & Configure
```powershell
git clone https://github.com/Ahmad-Hassan-421/OpenWord.git
cd OpenWord
```
- Copy `backend/.env.example` → `backend/.env` (never commit `.env`).
- Copy `android/local.properties.example` → `android/local.properties` and set `sdk.dir` and `API_BASE_URL` (`http://10.0.2.2:8080` for emulator, `https://openword.umarazam.com` for live API).

## 2. Run Backend & Tests
```powershell
cd backend
npm install
npm test      # Uses isolated embedded PostgreSQL (never touches .env DB)
npm start     # Starts API on http://localhost:8080
```
Check `http://localhost:8080/health` and `http://localhost:8080/ready`.

## 3. Run Android Lint, Tests & Build
```powershell
cd android
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat lintDebug testDebugUnitTest assembleDebug --no-daemon
```

## 4. Workflow & Standards
- See [CONTRIBUTING.md](../CONTRIBUTING.md) for branching (`feature/*`, `fix/*`, `chore/*`), Conventional Commits, and naming rules.
- Read [architecture.md](architecture.md) and [quick-reference.md](quick-reference.md).
- For production readiness rules and owner actions, see `docs/sdprg/COMPLIANCE.md`.
