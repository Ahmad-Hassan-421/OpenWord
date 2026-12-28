import { createHash, createHmac, randomBytes, timingSafeEqual } from 'node:crypto';
import jwt from 'jsonwebtoken';

const ISSUER = 'openword-api';
const EPHEMERAL_DEV_SECRET = randomBytes(32).toString('hex');

export const UUID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

export const hashToken = (value) => createHash('sha256').update(String(value)).digest('hex');

export const generateOpaqueToken = (bytes = 32) => randomBytes(bytes).toString('base64url');

export function verifyHmacSignature(rawBody, signatureHeader, secret) {
  if (!secret || !signatureHeader) return false;
  const provided = String(signatureHeader).replace(/^sha256=/i, '').trim();
  const expected = createHmac('sha256', secret).update(rawBody).digest('hex');
  const a = Buffer.from(provided, 'utf8');
  const b = Buffer.from(expected, 'utf8');
  if (a.length !== b.length) return false;
  return timingSafeEqual(a, b);
}

export function createJwtService(config) {
  const secret = config.jwtSecret || EPHEMERAL_DEV_SECRET;

  const sign = (claims, subject, expiresIn, jti) =>
    jwt.sign(claims, secret, {
      algorithm: 'HS256',
      issuer: ISSUER,
      subject,
      expiresIn,
      ...(jti ? { jwtid: jti } : {}),
    });

  const verify = (token, purpose) => {
    try {
      const claims = jwt.verify(token, secret, { algorithms: ['HS256'], issuer: ISSUER });
      return claims.purpose === purpose && UUID_PATTERN.test(claims.userId ?? '') ? claims : null;
    } catch {
      return null;
    }
  };

  return {
    generateSessionToken: (userId, email, role, { sessionId = null, expiresIn = '30d' } = {}) =>
      sign(
        { userId, email, role, purpose: 'session', ...(sessionId ? { sid: sessionId } : {}) },
        userId,
        expiresIn,
        sessionId ?? undefined,
      ),
    generateResetToken: (userId, otpId, email) =>
      sign({ userId, otpId, email, purpose: 'password_reset' }, userId, '15m'),
    generateUnsubscribeToken: (userId) => sign({ userId, purpose: 'unsubscribe' }, userId, '365d'),
    verifySessionToken: (token) => verify(token, 'session'),
    verifyResetToken: (token) => verify(token, 'password_reset'),
    verifyUnsubscribeToken: (token) => verify(token, 'unsubscribe'),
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
    return this.check(key, maxRequests, windowMs).allowed;
  }

  check(key, maxRequests, windowMs) {
    const now = Date.now();
    this.#sweep(now);
    const hits = (this.#buckets.get(key)?.hits ?? []).filter((at) => at >= now - windowMs);
    const allowed = hits.length < maxRequests;
    if (allowed) hits.push(now);
    this.#buckets.set(key, { hits, expiresAt: now + windowMs });
    const oldest = hits[0] ?? now;
    const retryAfterSeconds = allowed ? 0 : Math.max(1, Math.ceil((oldest + windowMs - now) / 1000));
    return { allowed, retryAfterSeconds, remaining: Math.max(0, maxRequests - hits.length) };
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
