import { existsSync, readFileSync } from 'node:fs';
import { log } from './log.js';

const REQUIRED_KEYS = [
  'DATABASE_URL',
  'BREVO_API_KEY',
  'BREVO_SENDER_EMAIL',
  'JWT_SECRET',
  'CRON_SECRET',
  'ADMIN_EMAIL',
];

function parseDotEnv(text) {
  const values = {};
  for (const rawLine of text.split(/\r?\n/)) {
    const line = rawLine.trim();
    const eq = line.indexOf('=');
    if (!line || line.startsWith('#') || eq === -1) continue;
    let value = line.slice(eq + 1).trim();
    const quote = value[0];
    if (value.length >= 2 && (quote === '"' || quote === "'") && value.endsWith(quote)) {
      value = value.slice(1, -1);
    }
    values[line.slice(0, eq).trim()] = value;
  }
  return values;
}

function parseList(raw) {
  return String(raw ?? '')
    .split(',')
    .map((item) => item.trim())
    .filter(Boolean);
}

function parsePort(raw) {
  const parsed = Number.parseInt(raw, 10);
  if (!Number.isInteger(parsed) || parsed < 1 || parsed > 65535) return 8080;
  return parsed;
}

/** Values in a local .env file win over process environment variables. */
export function loadConfig({ env = process.env, readDotEnv = true } = {}) {
  const file = readDotEnv ? ['.env', 'backend/.env'].find((path) => existsSync(path)) : undefined;
  const dot = file ? parseDotEnv(readFileSync(file, 'utf8')) : {};

  const get = (key, fallback = '') => {
    const value = (Object.hasOwn(dot, key) ? dot[key] : (env[key] ?? '')).trim();
    return value || fallback;
  };

  const appEnv = get('APP_ENV', 'development');
  const publicUrl = get('PUBLIC_URL', 'https://openword.umarazam.com').replace(/\/+$/, '');

  const config = {
    appName: get('APP_NAME', 'OpenWord'),
    port: parsePort(get('PORT', '8080')),
    appEnv,
    isProduction: appEnv === 'production',
    /** Address of this server as the app sees it, for pictures that it serves itself. */
    publicUrl,
    corsAllowedOrigins: parseList(get('CORS_ALLOWED_ORIGINS', publicUrl)),
    databaseUrl: get('DATABASE_URL'),
    databaseUser: get('DATABASE_USER'),
    databasePassword: get('DATABASE_PASSWORD'),
    brevoApiKey: get('BREVO_API_KEY'),
    brevoSenderEmail: get('BREVO_SENDER_EMAIL'),
    brevoSenderName: get('BREVO_SENDER_NAME', 'OpenWord'),
    jwtSecret: get('JWT_SECRET'),
    cronSecret: get('CRON_SECRET'),
    emailWebhookSecret: get('EMAIL_WEBHOOK_SECRET'),
    adminEmail: get('ADMIN_EMAIL'),
    firebaseServiceAccountBase64: get('FIREBASE_SERVICE_ACCOUNT_BASE64'),
    awsEndpointUrlS3: get('AWS_ENDPOINT_URL_S3').replace(/\/+$/, ''),
    awsAccessKeyId: get('AWS_ACCESS_KEY_ID'),
    awsSecretAccessKey: get('AWS_SECRET_ACCESS_KEY'),
    awsRegion: get('AWS_REGION', 'us-east-1'),
    avatarBucketName: get('AVATAR_BUCKET_NAME', 'uploads'),
    enableInternalCron: get('ENABLE_INTERNAL_CRON').toLowerCase() === 'true',
    minSupportedAppVersion: get('MIN_SUPPORTED_APP_VERSION', '1.0.0'),
    maintenanceMode: get('MAINTENANCE_MODE').toLowerCase() === 'true',
    maintenanceMessage: get(
      'MAINTENANCE_MESSAGE',
      'OpenWord is undergoing quick maintenance. Please try again in a few minutes.',
    ),
    featureFlags: {
      communityEnabled: get('FLAG_COMMUNITY_ENABLED', 'true').toLowerCase() !== 'false',
      leaguesEnabled: get('FLAG_LEAGUES_ENABLED', 'true').toLowerCase() !== 'false',
      avatarUploadsEnabled: get('FLAG_AVATAR_UPLOADS_ENABLED', 'true').toLowerCase() !== 'false',
      dataExportEnabled: get('FLAG_DATA_EXPORT_ENABLED', 'true').toLowerCase() !== 'false',
    },
    missingKeys: REQUIRED_KEYS.filter((key) => !get(key)),
  };

  config.isObjectStorageConfigured = Boolean(
    config.awsEndpointUrlS3 && config.awsAccessKeyId && config.awsSecretAccessKey,
  );
  if (config.isProduction && !config.jwtSecret) {
    throw new Error('JWT_SECRET must be set when APP_ENV=production.');
  }
  if (config.isProduction && config.jwtSecret.length < 32) {
    throw new Error('JWT_SECRET must be at least 32 characters when APP_ENV=production.');
  }

  if (config.missingKeys.length > 0) {
    log.warn(`Missing required configuration keys: ${config.missingKeys.join(', ')}`);
  }
  return config;
}
