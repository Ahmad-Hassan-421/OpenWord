# Secrets Inventory (Names Only — NO Values) — SDPRG 08.11

## Hostinger Backend Environment Variables
| Variable | Purpose | Owner / Source |
|---|---|---|
| `DATABASE_URL` | Neon PostgreSQL connection string | Neon Console |
| `JWT_SECRET` | HS256 JWT signing secret (≥ 32 bytes / 64 hex chars) | Generated secret |
| `CRON_SECRET` | Bearer secret for `/api/cron/streak-reminders` | Generated secret |
| `EMAIL_WEBHOOK_SECRET` | HMAC-SHA-256 secret for `/api/webhooks/email` | Generated secret |
| `BREVO_API_KEY` | Brevo transactional email API key | Brevo Console |
| `BREVO_SENDER_EMAIL` | Verified sender email address | Brevo Console |
| `ADMIN_EMAIL` | Initial admin email for role promotion & support | Owner |
| `FIREBASE_SERVICE_ACCOUNT_BASE64` | Base64-encoded Firebase Admin service account JSON | Firebase Console |
| `AWS_ENDPOINT_URL_S3` | Neon Object Storage S3 endpoint | Neon Console |
| `AWS_ACCESS_KEY_ID` | Neon Object Storage access key ID | Neon Console |
| `AWS_SECRET_ACCESS_KEY` | Neon Object Storage secret key | Neon Console |

## GitHub Actions Secrets
| Secret | Purpose |
|---|---|
| `CRON_SECRET` | Used by `.github/workflows/streak-cron.yml` |
| `GOOGLE_SERVICES_JSON_BASE64` | Optional FCM client config for CI builds |
| `ANDROID_KEYSTORE_BASE64` | Base64-encoded release signing `.jks` |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore password |
| `ANDROID_KEY_ALIAS` | Key alias (`openword`) |
| `ANDROID_KEY_PASSWORD` | Key password |

**Rotation policy:** Rotate secrets every 180 days or immediately after any suspected exposure.
