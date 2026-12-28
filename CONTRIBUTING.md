# Contributing to OpenWord

Thanks for contributing! Please follow these conventions to keep the codebase clean and safe.

## Branching Model
- `main` — protected production branch (do not commit directly).
- `feature/<short-name>` — new features.
- `fix/<short-name>` — bug fixes.
- `chore/<short-name>` — compliance, docs, dependency updates, refactoring.
- `release/v<major>.<minor>.<patch>` — release preparation.

## Commit Convention
Use [Conventional Commits](https://www.conventionalcommits.org/):
- `feat(scope): add feature`
- `fix(scope): fix bug`
- `sec(scope): security hardening`
- `docs(scope): update documentation`
- `test(scope): add or update tests`
- `chore(scope): tooling or version bump`

## Naming Conventions
- **Android (Kotlin):** `UpperCamelCase` classes/composables, `lowerCamelCase` functions/properties, `UPPER_SNAKE_CASE` constants.
- **Backend (JavaScript ESM):** `camelCase` files/functions/variables, `PascalCase` classes, `snake_case` SQL tables and columns.

## Local Verification Before Opening a PR
```powershell
# Backend (Node.js 22+)
cd backend
npm test

# Android (JDK 21)
cd android
.\gradlew.bat lintDebug testDebugUnitTest assembleDebug --no-daemon
```

## Security Rules
- Never commit `.env`, keystores, `google-services.json`, or any secret values.
- Never log passwords, tokens, OTP codes, or full email addresses.
- Always use parameterized SQL queries (`$1`, `$2`) and validate untrusted request bodies.
- See `docs/sdprg/security.md` and `docs/onboarding.md` for details.
