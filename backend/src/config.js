import { existsSync, readFileSync } from 'node:fs';
import { log } from './log.js';

const REQUIRED_KEYS = [
  'DATABASE_URL',
  'GEMINI_API_KEY',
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

/** Values in a local .env file win over process environment variables. */
export function loadConfig({ env = process.env, readDotEnv = true } = {}) {
  const file = readDotEnv ? ['.env', 'backend/.env'].find((path) => existsSync(path)) : undefined;
  const dot = file ? parseDotEnv(readFileSync(file, 'utf8')) : {};

  const get = (key, fallback = '') => {
    const value = (Object.hasOwn(dot, key) ? dot[key] : (env[key] ?? '')).trim();
    return value || fallback;
  };

  const config = {
    appName: get('APP_NAME', 'OpenWord'),
    port: Number.parseInt(get('PORT', '8080'), 10) || 8080,
    appEnv: get('APP_ENV', 'development'),
    databaseUrl: get('DATABASE_URL'),
    databaseUser: get('DATABASE_USER'),
    databasePassword: get('DATABASE_PASSWORD'),
    geminiApiKey: get('GEMINI_API_KEY'),
    geminiModel: get('GEMINI_MODEL', 'gemini-3.5-flash-lite'),
    geminiBaseUrl: get('GEMINI_BASE_URL', 'https://generativelanguage.googleapis.com'),
    brevoApiKey: get('BREVO_API_KEY'),
    brevoSenderEmail: get('BREVO_SENDER_EMAIL'),
    brevoSenderName: get('BREVO_SENDER_NAME', 'OpenWord'),
    jwtSecret: get('JWT_SECRET'),
    cronSecret: get('CRON_SECRET'),
    adminEmail: get('ADMIN_EMAIL'),
    firebaseServiceAccountBase64: get('FIREBASE_SERVICE_ACCOUNT_BASE64'),
    awsEndpointUrlS3: get('AWS_ENDPOINT_URL_S3').replace(/\/+$/, ''),
    awsAccessKeyId: get('AWS_ACCESS_KEY_ID'),
    awsSecretAccessKey: get('AWS_SECRET_ACCESS_KEY'),
    awsRegion: get('AWS_REGION', 'us-east-1'),
    avatarBucketName: get('AVATAR_BUCKET_NAME', 'uploads'),
    enableInternalCron: get('ENABLE_INTERNAL_CRON').toLowerCase() === 'true',
    missingKeys: REQUIRED_KEYS.filter((key) => !get(key)),
  };

  config.isObjectStorageConfigured = Boolean(
    config.awsEndpointUrlS3 && config.awsAccessKeyId && config.awsSecretAccessKey,
  );
  if (config.appEnv === 'production' && !config.jwtSecret) {
    throw new Error('JWT_SECRET must be set when APP_ENV=production.');
  }

  if (config.missingKeys.length > 0) {
    log.warn(`Missing required configuration keys: ${config.missingKeys.join(', ')}`);
  }
  return config;
}
