import { randomInt, randomUUID } from 'node:crypto';
import bcrypt from 'bcryptjs';
import { OpenWordError, badRequest, conflict, forbidden, unauthorized } from '../errors.js';
import { accountSnapshot } from '../learners.js';
import { bodyParser, requireDifficulty } from '../requests.js';
import { flag, text } from '../schemaTypes.js';
import { isValidEmail, validatePassword, validateUsername } from '../security.js';
import { requireUnlockedAvatar } from '../services/avatars.js';
import { resolveZone } from '../services/streak.js';
import { capitalize, isBlank } from '../util.js';

const PASSWORD_COST = 12;
const OTP_COST = 10;
const MAX_OTP_ATTEMPTS = 5;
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

export function authRoutes(app, { config, db, jwt, course, email: mailer, background, session }) {
  const roleFor = (email, currentRole) =>
    config.adminEmail && email === config.adminEmail.toLowerCase() ? 'admin' : currentRole;
  const findByEmail = (email) => db.one('SELECT * FROM users WHERE LOWER(email) = $1', [email]);
  const isUsernameTaken = (username, exceptUserId) =>
    db
      .one('SELECT id FROM users WHERE LOWER(username) = $1', [username.toLowerCase()])
      .then((owner) => owner !== null && owner.id !== exceptUserId);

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
    const user = await db.one(
      `INSERT INTO users (id, email, password_hash, display_name, username, role, timezone, privacy_policy_version)
       SELECT gen_random_uuid(), $1, $2, $3, $4, $5, $6, $7
       WHERE NOT EXISTS (SELECT 1 FROM users WHERE LOWER(email) = $1)
       ON CONFLICT (email) DO NOTHING RETURNING id`,
      [
        email,
        passwordHash,
        displayName,
        username,
        role,
        resolveZone(body.timezone),
        (body.privacyPolicyVersion.trim() || '1.0').slice(0, 20),
      ],
    );
    if (!user) throw conflict('email_exists', 'An OpenWord account already exists for this email.');

    background(() => mailer.sendWelcome({ id: user.id, email, displayName }, { displayName, username }));
    reply.code(201);
    return accountSnapshot(db, user.id, jwt.generateSessionToken(user.id, email, role));
  });

  app.post('/api/auth/login', async (request) => {
    const body = parseLogin(request);
    const email = cleanEmail(body.email);
    if (!email) throw badRequest('missing_email', 'Please enter your email address.');
    requireEmail(email);
    if (isBlank(body.password)) throw badRequest('missing_password', 'Please enter your password.');
    const user = await findByEmail(email);
    if (!user) {
      throw unauthorized('email_not_found', 'There is no OpenWord account with this email address.');
    }
    if (!(await bcrypt.compare(body.password, user.password_hash))) {
      throw unauthorized('wrong_password', 'This password is not correct. Try again or reset it.');
    }
    if (user.deleted_at) {
      throw forbidden(
        'account_deactivated',
        'This account has been deactivated. Please contact support or an admin to restore it.',
      );
    }

    const role = roleFor(email, user.role);
    await db.query(
      `UPDATE users SET role = $2, timezone = COALESCE($3, timezone), updated_at = now() WHERE id = $1`,
      [user.id, role, zoneOrNull(body.timezone)],
    );
    return accountSnapshot(db, user.id, jwt.generateSessionToken(user.id, email, role));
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
    await db.tx(async (q) => {
      const [otp] = await q(
        'UPDATE password_reset_otps SET used_at = now() WHERE id = $1 AND used_at IS NULL RETURNING id',
        [claims.otpId],
      );
      if (!otp) throw badRequest('otp_already_used', 'This reset token has already been used.');
      await q('UPDATE users SET password_hash = $2, updated_at = now() WHERE id = $1', [
        claims.userId,
        passwordHash,
      ]);
    });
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
