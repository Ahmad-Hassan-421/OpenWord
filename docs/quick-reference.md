# OpenWord Quick Reference Guide

## Key Commands
| Task | Command |
|---|---|
| Backend install | `cd backend && npm install` |
| Backend dev server | `cd backend && npm run dev` |
| Backend tests | `cd backend && npm test` |
| Backend audit | `cd backend && npm audit --audit-level=high` |
| Android lint + tests + debug APK | `cd android && .\gradlew.bat lintDebug testDebugUnitTest assembleDebug --no-daemon` |
| Android release APK (requires keystore env) | `cd android && .\gradlew.bat assembleRelease --no-daemon` |

## Environments
- **Local:** `http://10.0.2.2:8080` (Android emulator) / `http://localhost:8080`
- **Production API:** `https://openword.umarazam.com` (Hostinger Node.js 22)
- **Health / Ready:** `GET /health` | `GET /ready`
- **App Config:** `GET /api/app/config`
- **Releases:** `https://github.com/Ahmad-Hassan-421/OpenWord/releases`

## Key Folders
- `android/app/src/main/kotlin/com/openword/app/core/` — config, logging, network, storage, security, utils
- `android/app/src/main/kotlin/com/openword/app/ui/` — screens, components, theme, navigation, ViewModels
- `backend/src/` — Fastify app, config, DB, schema migrations, routes, game logic, services
- `backend/test/` — unit, API, curriculum, game, server & SDPRG tests
- `docs/sdprg/` — compliance tracker, final report, security/retention/ops guides, test checklists
- `docs/legal/` — DRAFT legal documents for owner/legal review

## Important Links
- [README](../README.md) · [Architecture](architecture.md) · [Onboarding](onboarding.md) · [User Manual](user-manual.md)
- [OpenAPI Spec](api/openapi.yaml) · [Changelog](../CHANGELOG.md) · [Contributing](../CONTRIBUTING.md)
- [SDPRG Compliance Tracker](sdprg/COMPLIANCE.md) · [SDPRG Final Report](sdprg/FINAL-REPORT.md)
