import jwt from 'jsonwebtoken';

const ISSUER = 'openword-api';
const FALLBACK_SECRET = 'openword-dev-fallback-secret-change-in-env';

export const UUID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

export function createJwtService(config) {
  const secret = config.jwtSecret || FALLBACK_SECRET;

  const sign = (claims, subject, expiresIn) =>
    jwt.sign(claims, secret, { algorithm: 'HS256', issuer: ISSUER, subject, expiresIn });

  const verify = (token, purpose) => {
    try {
      const claims = jwt.verify(token, secret, { algorithms: ['HS256'], issuer: ISSUER });
      return claims.purpose === purpose && UUID_PATTERN.test(claims.userId ?? '') ? claims : null;
    } catch {
      return null;
    }
  };

  return {
    generateSessionToken: (userId, email, role) =>
      sign({ userId, email, role, purpose: 'session' }, userId, '30d'),
    generateResetToken: (userId, otpId, email) =>
      sign({ userId, otpId, email, purpose: 'password_reset' }, userId, '15m'),
    verifySessionToken: (token) => verify(token, 'session'),
    verifyResetToken: (token) => verify(token, 'password_reset'),
  };
}

export function validatePassword(password) {
  if (password.length < 8) return 'Password must be at least 8 characters long.';
  if (!/[A-Z]/.test(password)) return 'Password must include at least one uppercase letter.';
  if (!/[a-z]/.test(password)) return 'Password must include at least one lowercase letter.';
  if (!/[0-9]/.test(password)) return 'Password must include at least one number.';
  if (!/[^A-Za-z0-9]/.test(password)) return 'Password must include at least one special character.';
  return null;
}

export const isValidEmail = (email) => /^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/.test(email.trim());

export function validateUsername(username) {
  return /^[a-zA-Z0-9_]{3,24}$/.test(username.trim())
    ? null
    : 'Username must be 3–24 characters using only letters, numbers, or underscores.';
}

export class SlidingWindowRateLimiter {
  #buckets = new Map();
  #lastSweep = Date.now();

  allow(key, maxRequests, windowMs) {
    const now = Date.now();
    this.#sweep(now);
    const hits = (this.#buckets.get(key)?.hits ?? []).filter((at) => at >= now - windowMs);
    const allowed = hits.length < maxRequests;
    if (allowed) hits.push(now);
    this.#buckets.set(key, { hits, expiresAt: now + windowMs });
    return allowed;
  }

  /** Drops idle clients so the map cannot grow without bound. */
  #sweep(now) {
    if (now - this.#lastSweep < 60_000) return;
    this.#lastSweep = now;
    for (const [key, bucket] of this.#buckets) {
      if (bucket.expiresAt < now) this.#buckets.delete(key);
    }
  }
}
