import { randomInt, randomUUID } from 'node:crypto';
import bcrypt from 'bcryptjs';
import { OpenWordError, badRequest, conflict, forbidden, unauthorized } from '../errors.js';
import { accountSnapshot } from '../learners.js';
import { bodyParser, requireDifficulty, requireUuid } from '../requests.js';
import { flag, text } from '../schemaTypes.js';
import {
  generateOpaqueToken,
  hashToken,
  isValidEmail,
  validatePassword,
  validateUsername,
} from '../security.js';
import { clientIpOf, recordAudit } from '../services/audit.js';
import { requireUnlockedAvatar } from '../services/avatars.js';
import { resolveZone } from '../services/streak.js';
import { capitalize, isBlank } from '../util.js';

const PASSWORD_COST = 12;
const OTP_COST = 10;
const MAX_OTP_ATTEMPTS = 5;
const MAX_FAILED_LOGINS = 5;
const LOCKOUT_MINUTES = 15;
const REFRESH_TTL_DAYS = 30;
export const MAX_AVATAR_URL_LENGTH = 600_000;

const parseSignUp = bodyParser({
  email: text(),
  password: text(),
  displayName: text(null),
  timezone: text(null),
  privacyPolicyAccepted: flag(false),
  privacyPolicyVersion: text('1.0'),
});
const parseLogin = bodyParser({ email: text(), password: text(), timezone: text(null) });
const parseRefresh = bodyParser({ refreshToken: text() });
const parseOtpRequest = bodyParser({ email: text() });
const parseOtpCheck = bodyParser({ email: text(), otp: text() });
const parseReset = bodyParser({ resetToken: text(), newPassword: text() });
const parseOnboarding = bodyParser({
  displayName: text(),
  username: text(),
  avatarUrl: text(null),
  languageCode: text(),
  difficulty: text(),
  timezone: text(null),
});

const cleanEmail = (raw) => raw.trim().toLowerCase();
/** Null when the client sent no timezone, so that the stored one is kept. */
export const zoneOrNull = (timezone) => (isBlank(timezone) ? null : resolveZone(timezone));

function requireEmail(raw) {
  const email = cleanEmail(raw);
  if (!isValidEmail(email)) throw badRequest('invalid_email', 'Please enter a valid email address.');
  return email;
}

export function requireStrongPassword(password) {
  const problem = validatePassword(password);
  if (problem) throw badRequest('weak_password', problem);
}

export const hashPassword = (password) => bcrypt.hash(password, PASSWORD_COST);

function deviceMetaFrom(request) {
  const rawLabel = request.headers?.['x-device-label'] || request.headers?.['user-agent'] || 'Android device';
  const rawPlatform = request.headers?.['x-app-platform'] || 'android';
  return {
    deviceLabel: String(rawLabel).slice(0, 120),
    platform: String(rawPlatform).slice(0, 20),
    ip: clientIpOf(request).slice(0, 64),
  };
}

export function authRoutes(app, { config, db, jwt, course, email: mailer, background, session }) {
  const roleFor = (email, currentRole) =>
    config.adminEmail && email === config.adminEmail.toLowerCase() ? 'admin' : currentRole;
  const findByEmail = (email) => db.one('SELECT * FROM users WHERE LOWER(email) = $1', [email]);
  const isUsernameTaken = (username, exceptUserId) =>
    db
      .one('SELECT id FROM users WHERE LOWER(username) = $1', [username.toLowerCase()])
      .then((owner) => owner !== null && owner.id !== exceptUserId);

  async function issueSession(request, userId, email, role) {
    const supportsRefresh = request.headers?.['x-supports-refresh'] === '1';
    const sessionId = randomUUID();
    const familyId = randomUUID();
    const refreshToken = generateOpaqueToken(32);
    const refreshHash = hashToken(refreshToken);
    const meta = deviceMetaFrom(request);

    await db.query(
      `INSERT INTO user_sessions
         (id, user_id, token_family, refresh_token_hash, device_label, platform, ip_address, expires_at)
       VALUES ($1, $2, $3, $4, $5, $6, $7, now() + ($8 || ' days')::interval)`,
      [sessionId, userId, familyId, refreshHash, meta.deviceLabel, meta.platform, meta.ip, String(REFRESH_TTL_DAYS)],
    );

    const token = jwt.generateSessionToken(userId, email, role, {
      sessionId,
      expiresIn: supportsRefresh ? '1h' : '30d',
    });
    const snapshot = await accountSnapshot(db, userId, token);
    return supportsRefresh ? { ...snapshot, refreshToken, sessionId } : snapshot;
  }

  app.get('/api/languages', () =>
    db.query(
      `SELECT id, code, name, native_name AS "nativeName", is_rtl AS "isRtl", tts_locale AS "ttsLocale", description
       FROM languages ORDER BY name`,
    ),
  );

  app.get('/api/auth/check-username', async (request) => {
    const username = String(request.query.username ?? '').trim();
    const problem = validateUsername(username);
    if (problem) return { username, available: false, reason: problem };
    const taken = await isUsernameTaken(username);
    return {
      username: username.toLowerCase(),
      available: !taken,
      reason: taken ? `Username @${username} is already taken.` : null,
    };
  });

  app.post('/api/auth/signup', async (request, reply) => {
    const body = parseSignUp(request);
    if (!body.privacyPolicyAccepted) {
      throw badRequest(
        'privacy_policy_required',
        'You must read and agree to the OpenWord Privacy Policy to create an account.',
      );
    }
    const email = requireEmail(body.email);
    requireStrongPassword(body.password);

    const passwordHash = await hashPassword(body.password);
    const displayName = body.displayName?.trim() || capitalize(email.split('@')[0]).slice(0, 32);
    const username = `learner_${randomUUID().replaceAll('-', '').slice(0, 10)}`;
    const role = roleFor(email, 'user');
    const policyVersion = (body.privacyPolicyVersion.trim() || '1.0').slice(0, 20);
    const user = await db.one(
      `INSERT INTO users (id, email, password_hash, display_name, username, role, timezone, privacy_policy_version)
       SELECT gen_random_uuid(), $1, $2, $3, $4, $5, $6, $7
       WHERE NOT EXISTS (SELECT 1 FROM users WHERE LOWER(email) = $1)
       ON CONFLICT (email) DO NOTHING RETURNING id`,
      [email, passwordHash, displayName, username, role, resolveZone(body.timezone), policyVersion],
    );
    if (!user) throw conflict('email_exists', 'An OpenWord account already exists for this email.');

    await db.query(
      `INSERT INTO user_consents (user_id, consent_type, version, granted, source)
       VALUES ($1, 'privacy_policy', $2, true, 'signup')`,
      [user.id, policyVersion],
    );
    background(() =>
      recordAudit(db, {
        actorUserId: user.id,
        action: 'auth.signup',
        targetType: 'user',
        targetId: user.id,
        request,
      }),
    );
    background(() => mailer.sendWelcome({ id: user.id, email, displayName }, { displayName, username }));
    reply.code(201);
    return issueSession(request, user.id, email, role);
  });

  app.post('/api/auth/login', async (request) => {
    const body = parseLogin(request);
    const email = cleanEmail(body.email);
    if (!email) throw badRequest('missing_email', 'Please enter your email address.');
    requireEmail(email);
    if (isBlank(body.password)) throw badRequest('missing_password', 'Please enter your password.');

    // Check account lockout (SDPRG 05.16 brute-force protection).
    const lock = await db.one(
      `SELECT failed_count, locked_until, locked_until > now() AS is_locked
       FROM login_attempts WHERE email = $1`,
      [email],
    );
    if (lock?.is_locked) {
      const retryAfterSeconds = Math.max(
        1,
        Math.ceil((new Date(lock.locked_until).getTime() - Date.now()) / 1000),
      );
      throw new OpenWordError(
        429,
        'account_locked',
        'Too many failed sign-in attempts. Please wait a few minutes or reset your password.',
        { retryAfterSeconds },
      );
    }

    const user = await findByEmail(email);
    const passwordMatches = user ? await bcrypt.compare(body.password, user.password_hash) : false;

    // Generic error avoids leaking whether an account exists (SDPRG 05.16).
    if (!user || !passwordMatches) {
      const attempt = await db.one(
        `INSERT INTO login_attempts (email, failed_count, locked_until, last_failed_at)
         VALUES ($1, 1, NULL, now())
         ON CONFLICT (email) DO UPDATE SET
           failed_count = CASE
             WHEN login_attempts.last_failed_at < now() - ($3 || ' minutes')::interval THEN 1
             ELSE login_attempts.failed_count + 1
           END,
           locked_until = CASE
             WHEN (CASE WHEN login_attempts.last_failed_at < now() - ($3 || ' minutes')::interval THEN 1 ELSE login_attempts.failed_count + 1 END) >= $2
             THEN now() + ($3 || ' minutes')::interval
             ELSE NULL
           END,
           last_failed_at = now()
         RETURNING failed_count, locked_until`,
        [email, MAX_FAILED_LOGINS, String(LOCKOUT_MINUTES)],
      );
      background(() =>
        recordAudit(db, {
          actorUserId: user?.id ?? null,
          action: attempt?.locked_until ? 'auth.lockout' : 'auth.login_failed',
          targetType: 'user',
          targetId: user?.id ?? null,
          outcome: 'failure',
          request,
          metadata: { failedCount: attempt?.failed_count ?? 1 },
        }),
      );
      if (user && attempt?.locked_until) {
        background(() =>
          mailer.sendSecurityAlert(
            { id: user.id, email: user.email, displayName: user.display_name },
            {
              eventTitle: 'Account Temporarily Locked',
              eventDetail: `We temporarily locked sign-in for ${LOCKOUT_MINUTES} minutes after ${MAX_FAILED_LOGINS} failed attempts.`,
            },
          ),
        );
      }
      throw unauthorized('invalid_credentials', 'Email or password is incorrect.');
    }

    if (user.deleted_at) {
      throw forbidden(
        'account_deactivated',
        'This account has been deactivated. Please contact support or an admin to restore it.',
      );
    }

    await db.query('DELETE FROM login_attempts WHERE email = $1', [email]);
    const role = roleFor(email, user.role);
    await db.query(
      `UPDATE users SET role = $2, timezone = COALESCE($3, timezone), updated_at = now() WHERE id = $1`,
      [user.id, role, zoneOrNull(body.timezone)],
    );
    background(() =>
      recordAudit(db, {
        actorUserId: user.id,
        action: 'auth.login',
        targetType: 'user',
        targetId: user.id,
        request,
      }),
    );
    return issueSession(request, user.id, email, role);
  });

  /** Rotating refresh token endpoint with reuse detection (SDPRG 05.08, 05.21). */
  app.post('/api/auth/refresh', async (request) => {
    const { refreshToken } = parseRefresh(request);
    const trimmed = refreshToken.trim();
    if (!trimmed) throw unauthorized('invalid_refresh_token', 'Refresh token is required.');

    const tokenHash = hashToken(trimmed);
    const existing = await db.one(
      `SELECT s.*, u.email, u.role, u.deleted_at
       FROM user_sessions s JOIN users u ON u.id = s.user_id
       WHERE s.refresh_token_hash = $1`,
      [tokenHash],
    );
    if (!existing) throw unauthorized('invalid_refresh_token', 'Session expired. Please sign in again.');

    // Reuse detection: if an already-revoked token is replayed, revoke the entire token family.
    if (existing.revoked_at) {
      await db.query(
        'UPDATE user_sessions SET revoked_at = now() WHERE token_family = $1 AND revoked_at IS NULL',
        [existing.token_family],
      );
      background(() =>
        recordAudit(db, {
          actorUserId: existing.user_id,
          action: 'auth.refresh_reuse_detected',
          targetType: 'session',
          targetId: existing.id,
          outcome: 'blocked',
          request,
        }),
      );
      throw unauthorized('session_compromised', 'Session was revoked for security. Please sign in again.');
    }

    if (new Date(existing.expires_at).getTime() <= Date.now() || existing.deleted_at) {
      throw unauthorized('session_expired', 'Session expired. Please sign in again.');
    }

    const newSessionId = randomUUID();
    const newRefreshToken = generateOpaqueToken(32);
    const newHash = hashToken(newRefreshToken);
    const meta = deviceMetaFrom(request);

    await db.tx(async (q) => {
      await q('UPDATE user_sessions SET revoked_at = now() WHERE id = $1', [existing.id]);
      await q(
        `INSERT INTO user_sessions
           (id, user_id, token_family, refresh_token_hash, device_label, platform, ip_address, expires_at)
         VALUES ($1, $2, $3, $4, $5, $6, $7, now() + ($8 || ' days')::interval)`,
        [
          newSessionId,
          existing.user_id,
          existing.token_family,
          newHash,
          meta.deviceLabel,
          meta.platform,
          meta.ip,
          String(REFRESH_TTL_DAYS),
        ],
      );
    });

    const role = roleFor(existing.email.toLowerCase(), existing.role);
    const accessToken = jwt.generateSessionToken(existing.user_id, existing.email, role, {
      sessionId: newSessionId,
      expiresIn: '1h',
    });
    return { token: accessToken, refreshToken: newRefreshToken, sessionId: newSessionId };
  });

  app.post('/api/auth/logout', session, async (request) => {
    if (request.sessionId) {
      await db.query('UPDATE user_sessions SET revoked_at = now() WHERE id = $1 AND user_id = $2', [
        request.sessionId,
        request.userId,
      ]);
    }
    background(() =>
      recordAudit(db, {
        actorUserId: request.userId,
        action: 'auth.logout',
        targetType: 'session',
        targetId: request.sessionId,
        request,
      }),
    );
    return { success: true, message: 'Signed out.' };
  });

  app.get('/api/auth/sessions', session, async (request) => {
    const rows = await db.query(
      `SELECT id, device_label AS "deviceLabel", platform, ip_address AS "ipAddress",
         last_active_at AS "lastActiveAt", created_at AS "createdAt"
       FROM user_sessions
       WHERE user_id = $1 AND revoked_at IS NULL AND expires_at > now()
       ORDER BY last_active_at DESC`,
      [request.userId],
    );
    return rows.map((row) => ({ ...row, isCurrent: row.id === request.sessionId }));
  });

  app.delete('/api/auth/sessions/:sessionId', session, async (request) => {
    const sid = requireUuid(request.params.sessionId, 'Invalid session ID');
    await db.query('UPDATE user_sessions SET revoked_at = now() WHERE id = $1 AND user_id = $2', [
      sid,
      request.userId,
    ]);
    background(() =>
      recordAudit(db, {
        actorUserId: request.userId,
        action: 'auth.session_revoked',
        targetType: 'session',
        targetId: sid,
        request,
      }),
    );
    return { success: true, message: 'Session revoked.' };
  });

  app.post('/api/auth/forgot-password/request-otp', async (request) => {
    const email = requireEmail(parseOtpRequest(request).email);
    const user = await findByEmail(email);
    if (user) {
      const otpCode = String(randomInt(100_000, 1_000_000));
      const otpHash = await bcrypt.hash(otpCode, OTP_COST);
      await db.tx(async (q) => {
        await q('UPDATE password_reset_otps SET used_at = now() WHERE user_id = $1 AND used_at IS NULL', [
          user.id,
        ]);
        await q(
          `INSERT INTO password_reset_otps (id, user_id, email, otp_hash, expires_at)
           VALUES (gen_random_uuid(), $1, $2, $3, now() + interval '15 minutes')`,
          [user.id, email, otpHash],
        );
      });
      const displayName = user.display_name;
      background(() =>
        mailer.sendPasswordReset({ id: user.id, email, displayName }, { displayName, otpCode }),
      );
    }
    return {
      success: true,
      message: `If an OpenWord account exists for ${email}, a 6-digit verification code has been sent.`,
    };
  });

  app.post('/api/auth/forgot-password/verify-otp', async (request) => {
    const body = parseOtpCheck(request);
    const email = cleanEmail(body.email);
    const code = body.otp.trim();
    if (!/^\d{6}$/.test(code)) {
      throw badRequest('invalid_otp', 'Please enter the 6-digit verification code.');
    }

    const otp = await db.one(
      `SELECT *, expires_at < now() AS is_expired FROM password_reset_otps
       WHERE email = $1 AND used_at IS NULL ORDER BY created_at DESC LIMIT 1`,
      [email],
    );
    if (!otp) {
      throw badRequest('otp_not_found', 'No active verification code found. Please request a new code.');
    }
    if (otp.is_expired) {
      throw badRequest('otp_expired', 'This verification code has expired. Please request a new one.');
    }
    // Counted before the comparison, so parallel guesses cannot get past the limit.
    const attempt = await db.one(
      'UPDATE password_reset_otps SET attempts = attempts + 1 WHERE id = $1 AND attempts < $2 RETURNING attempts',
      [otp.id, MAX_OTP_ATTEMPTS],
    );
    if (!attempt) {
      throw new OpenWordError(
        429,
        'otp_attempts_exceeded',
        'Maximum 5 verification attempts reached. Request a new code.',
      );
    }
    if (!(await bcrypt.compare(code, otp.otp_hash))) {
      const remaining = MAX_OTP_ATTEMPTS - attempt.attempts;
      throw unauthorized('otp_mismatch', `Incorrect verification code. ${remaining} attempt(s) remaining.`);
    }
    return { verified: true, resetToken: jwt.generateResetToken(otp.user_id, otp.id, email) };
  });

  app.post('/api/auth/forgot-password/reset', async (request) => {
    const body = parseReset(request);
    const claims = jwt.verifyResetToken(body.resetToken);
    if (!claims) {
      throw unauthorized('invalid_reset_token', 'Reset session expired. Please verify your code again.');
    }
    requireStrongPassword(body.newPassword);

    const passwordHash = await hashPassword(body.newPassword);
    let userRow = null;
    await db.tx(async (q) => {
      const [otp] = await q(
        'UPDATE password_reset_otps SET used_at = now() WHERE id = $1 AND used_at IS NULL RETURNING id',
        [claims.otpId],
      );
      if (!otp) throw badRequest('otp_already_used', 'This reset token has already been used.');
      [userRow] = await q(
        'UPDATE users SET password_hash = $2, updated_at = now() WHERE id = $1 RETURNING id, email, display_name',
        [claims.userId, passwordHash],
      );
      await q('UPDATE user_sessions SET revoked_at = now() WHERE user_id = $1 AND revoked_at IS NULL', [
        claims.userId,
      ]);
      await q('DELETE FROM login_attempts WHERE LOWER(email) = LOWER($1)', [claims.email]);
    });
    if (userRow) {
      background(() =>
        recordAudit(db, {
          actorUserId: userRow.id,
          action: 'auth.password_reset',
          targetType: 'user',
          targetId: userRow.id,
          request,
        }),
      );
      background(() =>
        mailer.sendSecurityAlert(
          { id: userRow.id, email: userRow.email, displayName: userRow.display_name },
          {
            eventTitle: 'Your Password Was Reset',
            eventDetail: 'Your OpenWord password was reset and all other active sessions were signed out.',
          },
        ),
      );
    }
    return { success: true, message: 'Your password has been updated. You can now log in.' };
  });

  app.get('/api/auth/me', session, (request) => accountSnapshot(db, request.userId));

  app.post('/api/onboarding/complete', session, async (request) => {
    const { userId } = request;
    const body = parseOnboarding(request);
    const displayName = body.displayName.trim();
    if (displayName.length < 2 || displayName.length > 40) {
      throw badRequest('invalid_display_name', 'Display name must be 2–40 characters.');
    }
    const username = body.username.trim().toLowerCase();
    const usernameProblem = validateUsername(username);
    if (usernameProblem) throw badRequest('invalid_username', usernameProblem);
    const difficulty = requireDifficulty(
      body.difficulty,
      'Difficulty must be beginner, intermediate, advanced, or fluent.',
    );
    const avatarUrl = body.avatarUrl?.trim() || null;
    if (avatarUrl?.length > MAX_AVATAR_URL_LENGTH) {
      throw badRequest('avatar_too_large', 'Profile photo is too large. Please pick a smaller image.');
    }
    await requireUnlockedAvatar(db, userId, avatarUrl);
    if (await isUsernameTaken(username, userId)) {
      throw conflict('username_taken', `Username @${username} is already taken.`);
    }
    const language = await db.one('SELECT id, code FROM languages WHERE code = $1', [
      body.languageCode.trim().toLowerCase(),
    ]);
    if (!language) throw badRequest('invalid_language', `Unsupported language code: ${body.languageCode}`);

    await db.tx(async (q) => {
      await q(
        `UPDATE users SET display_name = $2, username = $3, avatar_url = COALESCE($4, avatar_url),
           timezone = COALESCE($5, timezone), onboarding_completed = true, updated_at = now()
         WHERE id = $1`,
        [userId, displayName, username, avatarUrl, zoneOrNull(body.timezone)],
      );
      await course.activateLanguage(q, userId, language, difficulty);
    });
    return accountSnapshot(db, userId);
  });
}
