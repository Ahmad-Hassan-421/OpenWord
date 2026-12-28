const SENSITIVE_KEY =
  /pass(word)?|token|secret|authorization|cookie|api[-_]?key|(^|_)otp(_?(code|hash))?$|private[-_]?key|credential|database_url/i;
const EMAIL_PATTERN = /([a-zA-Z0-9._%+-])[a-zA-Z0-9._%+-]*@([a-zA-Z0-9.-]+\.[a-zA-Z]{2,})/g;

export function maskEmail(value) {
  return String(value).replace(EMAIL_PATTERN, (_, first, domain) => `${first}***@${domain}`);
}

export function redactValue(value, depth = 0) {
  if (value == null || depth > 5) return value;
  if (typeof value === 'string') {
    const masked = maskEmail(value);
    return masked.replace(/Bearer\s+[A-Za-z0-9\-._~+/]+=*/gi, 'Bearer [REDACTED]');
  }
  if (typeof value !== 'object') return value;
  if (Array.isArray(value)) return value.slice(0, 50).map((item) => redactValue(item, depth + 1));
  const out = {};
  for (const [key, val] of Object.entries(value)) {
    out[key] = SENSITIVE_KEY.test(key) ? '[REDACTED]' : redactValue(val, depth + 1);
  }
  return out;
}

const LEVELS = { debug: 10, info: 20, warn: 30, error: 40, silent: 100 };

function minLevel() {
  const configured = (process.env.LOG_LEVEL ?? '').toLowerCase();
  if (configured in LEVELS) return LEVELS[configured];
  return process.env.APP_ENV === 'production' ? LEVELS.info : LEVELS.debug;
}

function write(level, stream, message, errorOrMeta, maybeMeta) {
  if (LEVELS[level] < minLevel()) return;
  let error = null;
  let meta = null;
  if (errorOrMeta instanceof Error) {
    error = { name: errorOrMeta.name, message: redactValue(errorOrMeta.message) };
    if (process.env.APP_ENV !== 'production' && errorOrMeta.stack) {
      error.stack = redactValue(errorOrMeta.stack);
    }
    if (maybeMeta && typeof maybeMeta === 'object') meta = redactValue(maybeMeta);
  } else if (errorOrMeta && typeof errorOrMeta === 'object') {
    meta = redactValue(errorOrMeta);
  } else if (errorOrMeta != null) {
    meta = { detail: redactValue(String(errorOrMeta)) };
  }

  const entry = {
    timestamp: new Date().toISOString(),
    level,
    message: redactValue(String(message)),
    ...(meta ? { meta } : {}),
    ...(error ? { error } : {}),
  };
  stream.write(`${JSON.stringify(entry)}\n`);
}

export const log = {
  debug: (message, meta) => write('debug', process.stdout, message, meta),
  info: (message, meta) => write('info', process.stdout, message, meta),
  warn: (message, errorOrMeta, meta) => write('warn', process.stderr, message, errorOrMeta, meta),
  error: (message, errorOrMeta, meta) => write('error', process.stderr, message, errorOrMeta, meta),
};
