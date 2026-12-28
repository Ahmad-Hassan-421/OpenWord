import bcrypt from 'bcryptjs';
import { badRequest, conflict, notFound, unauthorized } from '../errors.js';
import { accountSnapshot, findEnrollment } from '../learners.js';
import { bodyParser, requireDifficulty, requireUuid } from '../requests.js';
import { flag, text } from '../schemaTypes.js';
import { recordAudit } from '../services/audit.js';
import { replaceAvatar, requireUnlockedAvatar } from '../services/avatars.js';
import { MAX_AVATAR_URL_LENGTH, hashPassword, requireStrongPassword, zoneOrNull } from './auth.js';

const parseProfile = bodyParser({
  displayName: text(),
  avatarUrl: text(null),
  resetAvatarToDefault: flag(false),
  timezone: text(null),
});
const parsePasswordChange = bodyParser({ currentPassword: text(), newPassword: text() });
const parseDifficultyRequest = bodyParser({
  enrollmentId: text(),
  requestedDifficulty: text(),
  reason: text(null),
});
const parseHardDelete = bodyParser({ password: text(), confirmationText: text() });
const parseDataExport = bodyParser({ password: text(null) });
const parsePreferences = bodyParser({
  streakEmails: flag(true),
  streakPushes: flag(true),
  communityPushes: flag(true),
  productEmails: flag(false),
});

export const DIFFICULTY_REQUEST_SELECT = `
  SELECT r.id, u.id AS "userId", u.display_name AS "userDisplayName", u.username AS "userUsername",
    u.email AS "userEmail", u.avatar_url AS "userAvatarUrl", r.enrollment_id AS "enrollmentId",
    l.name AS "languageName", r.current_difficulty AS "currentDifficulty",
    r.requested_difficulty AS "requestedDifficulty",
    r.current_chapter_at_request AS "currentChapterAtRequest", r.reason, r.status,
    r.admin_note AS "adminNote", r.reviewed_at AS "reviewedAt", r.created_at AS "createdAt"
  FROM difficulty_change_requests r
    JOIN users u ON u.id = r.user_id
    JOIN languages l ON l.id = r.language_id`;

/** Reads the `avatar` or `file` part, or else the first file that was sent. */
async function readAvatar(request) {
  let avatar = null;
  if (request.isMultipart()) {
    for await (const part of request.files()) {
      const isNamed = part.fieldname === 'avatar' || part.fieldname === 'file';
      const bytes = await part.toBuffer();
      if (isNamed || !avatar) avatar = { bytes, contentType: part.mimetype };
    }
  }
  if (!avatar) throw badRequest('missing_file', 'Please attach an avatar image file.');
  return avatar;
}

export function profileRoutes(app, { db, avatars, email: mailer, background, session }) {
  app.post('/api/profile/avatar', session, async (request) => {
    const { bytes, contentType } = await readAvatar(request);
    const uploaded = await avatars.upload(request.userId, bytes, contentType);
    const previousKey = await replaceAvatar(db, request.userId, uploaded);
    if (previousKey !== uploaded.objectKey) await avatars.deleteQuietly(previousKey);
    const { user, enrollments, activeEnrollment } = await accountSnapshot(db, request.userId);
    return { avatarUrl: uploaded.publicUrl, user, enrollments, activeEnrollment };
  });

  app.delete('/api/profile/avatar', session, async (request) => {
    await avatars.deleteQuietly(await replaceAvatar(db, request.userId));
    return accountSnapshot(db, request.userId);
  });

  app.put('/api/profile', session, async (request) => {
    const body = parseProfile(request);
    const displayName = body.displayName.trim();
    if (displayName.length < 2 || displayName.length > 40) {
      throw badRequest('invalid_name', 'Display name must be 2–40 characters.');
    }
    const avatarUrl = body.avatarUrl?.trim() || null;
    if (avatarUrl?.length > MAX_AVATAR_URL_LENGTH) {
      throw badRequest('avatar_too_large', 'Image is too large.');
    }
    await requireUnlockedAvatar(db, request.userId, avatarUrl);

    if (body.resetAvatarToDefault) await avatars.deleteQuietly(await replaceAvatar(db, request.userId));
    await db.query(
      `UPDATE users SET display_name = $2, avatar_url = COALESCE($3, avatar_url),
         timezone = COALESCE($4, timezone), updated_at = now()
       WHERE id = $1`,
      [request.userId, displayName, body.resetAvatarToDefault ? null : avatarUrl, zoneOrNull(body.timezone)],
    );
    return accountSnapshot(db, request.userId);
  });

  app.post('/api/profile/change-password', session, async (request) => {
    const body = parsePasswordChange(request);
    requireStrongPassword(body.newPassword);
    const user = await db.one('SELECT id, email, display_name, password_hash FROM users WHERE id = $1', [
      request.userId,
    ]);
    if (!user) throw notFound('User not found');
    if (!(await bcrypt.compare(body.currentPassword, user.password_hash))) {
      throw unauthorized('wrong_password', 'Current password is incorrect.');
    }
    await db.tx(async (q) => {
      await q('UPDATE users SET password_hash = $2, updated_at = now() WHERE id = $1', [
        request.userId,
        await hashPassword(body.newPassword),
      ]);
      // Revoke all other sessions on password change (SDPRG 05.08, 05.21).
      await q(
        `UPDATE user_sessions SET revoked_at = now()
         WHERE user_id = $1 AND revoked_at IS NULL AND ($2::uuid IS NULL OR id <> $2)`,
        [request.userId, request.sessionId ?? null],
      );
    });
    background(() =>
      recordAudit(db, {
        actorUserId: request.userId,
        action: 'profile.password_changed',
        targetType: 'user',
        targetId: request.userId,
        request,
      }),
    );
    background(() =>
      mailer.sendSecurityAlert(
        { id: user.id, email: user.email, displayName: user.display_name },
        {
          eventTitle: 'Your Password Was Changed',
          eventDetail: 'Your OpenWord password was updated and all other active sessions were signed out.',
        },
      ),
    );
    return { success: true, message: 'Password updated successfully.' };
  });

  app.get('/api/profile/preferences', session, async (request) => {
    const row = await db.one(
      `SELECT streak_emails AS "streakEmails", streak_pushes AS "streakPushes",
         community_pushes AS "communityPushes", product_emails AS "productEmails"
       FROM notification_preferences WHERE user_id = $1`,
      [request.userId],
    );
    return row ?? { streakEmails: true, streakPushes: true, communityPushes: true, productEmails: false };
  });

  app.put('/api/profile/preferences', session, async (request) => {
    const prefs = parsePreferences(request);
    await db.tx(async (q) => {
      await q(
        `INSERT INTO notification_preferences (user_id, streak_emails, streak_pushes, community_pushes, product_emails, updated_at)
         VALUES ($1, $2, $3, $4, $5, now())
         ON CONFLICT (user_id) DO UPDATE SET
           streak_emails = EXCLUDED.streak_emails,
           streak_pushes = EXCLUDED.streak_pushes,
           community_pushes = EXCLUDED.community_pushes,
           product_emails = EXCLUDED.product_emails,
           updated_at = now()`,
        [request.userId, prefs.streakEmails, prefs.streakPushes, prefs.communityPushes, prefs.productEmails],
      );
      await q(
        `INSERT INTO user_consents (user_id, consent_type, version, granted, source)
         VALUES ($1, 'streak_emails', '1.0', $2, 'settings'),
                ($1, 'streak_pushes', '1.0', $3, 'settings'),
                ($1, 'product_emails', '1.0', $4, 'settings')`,
        [request.userId, prefs.streakEmails, prefs.streakPushes, prefs.productEmails],
      );
    });
    return { success: true, ...prefs };
  });

  /** Machine-readable personal data export (SDPRG 06.07 & 06.12). Identity re-verified via password. */
  app.post('/api/profile/data-export', session, async (request) => {
    const body = parseDataExport(request);
    const user = await db.one('SELECT * FROM users WHERE id = $1 AND deleted_at IS NULL', [request.userId]);
    if (!user) throw notFound('User not found.');
    if (!body.password || !(await bcrypt.compare(body.password, user.password_hash))) {
      throw unauthorized('wrong_password', 'Please confirm your current password to export your data.');
    }

    const [enrollments, achievements, avatarsList, posts, consents, preferences] = await Promise.all([
      db.query(
        `SELECT l.code AS "languageCode", l.name AS "languageName", e.difficulty,
           e.current_chapter_number AS "currentChapterNumber", e.current_lesson_number AS "currentLessonNumber",
           e.language_xp AS "languageXp", e.created_at AS "enrolledAt"
         FROM user_language_enrollments e JOIN languages l ON l.id = e.language_id
         WHERE e.user_id = $1 ORDER BY e.created_at`,
        [request.userId],
      ),
      db.query(
        'SELECT code, unlocked_at AS "unlockedAt" FROM user_achievements WHERE user_id = $1 ORDER BY unlocked_at',
        [request.userId],
      ),
      db.query(
        'SELECT avatar_id AS "avatarId", pieces, source, unlocked_at AS "unlockedAt" FROM user_avatars WHERE user_id = $1 ORDER BY avatar_id',
        [request.userId],
      ),
      db.query(
        'SELECT id, body, attachment, like_count AS "likeCount", created_at AS "createdAt" FROM posts WHERE user_id = $1 AND deleted_at IS NULL ORDER BY created_at DESC',
        [request.userId],
      ),
      db.query(
        'SELECT consent_type AS "type", version, granted, source, recorded_at AS "recordedAt" FROM user_consents WHERE user_id = $1 ORDER BY recorded_at DESC',
        [request.userId],
      ),
      db.one(
        `SELECT streak_emails AS "streakEmails", streak_pushes AS "streakPushes",
           community_pushes AS "communityPushes", product_emails AS "productEmails"
         FROM notification_preferences WHERE user_id = $1`,
        [request.userId],
      ),
    ]);

    background(() =>
      recordAudit(db, {
        actorUserId: request.userId,
        action: 'profile.data_exported',
        targetType: 'user',
        targetId: request.userId,
        request,
      }),
    );

    return {
      schemaVersion: '1.0',
      exportedAt: new Date().toISOString(),
      description: 'OpenWord personal data portability export (JSON).',
      profile: {
        id: user.id,
        email: user.email,
        displayName: user.display_name,
        username: user.username,
        timezone: user.timezone,
        totalXp: user.total_xp,
        currentStreak: user.current_streak,
        longestStreak: user.longest_streak,
        lessonsCompleted: user.lessons_completed,
        leagueTier: user.league_tier,
        privacyPolicyAcceptedAt: user.privacy_policy_accepted_at,
        privacyPolicyVersion: user.privacy_policy_version,
        createdAt: user.created_at,
      },
      enrollments,
      achievements,
      avatars: avatarsList,
      posts,
      consents,
      notificationPreferences: preferences ?? {
        streakEmails: true,
        streakPushes: true,
        communityPushes: true,
        productEmails: false,
      },
    };
  });

  app.get('/api/difficulty-requests', session, (request) =>
    db.query(`${DIFFICULTY_REQUEST_SELECT} WHERE r.user_id = $1 ORDER BY r.created_at DESC`, [
      request.userId,
    ]),
  );

  app.post('/api/difficulty-requests', session, async (request, reply) => {
    const body = parseDifficultyRequest(request);
    const enrollmentId = requireUuid(body.enrollmentId, 'Invalid enrollmentId');
    const requested = requireDifficulty(body.requestedDifficulty, 'Invalid requested difficulty.');
    const enrollment = await findEnrollment(db, enrollmentId, request.userId);
    if (!enrollment) throw notFound('Enrollment not found.');
    if (enrollment.difficulty === requested) {
      throw badRequest('same_difficulty', `Your language is already at ${requested} tier.`);
    }

    const created = await db.one(
      `INSERT INTO difficulty_change_requests (id, user_id, enrollment_id, language_id, current_difficulty,
         requested_difficulty, current_chapter_at_request, reason)
       SELECT gen_random_uuid(), $1, $2, $3, $4, $5, $6, $7
       WHERE NOT EXISTS (
         SELECT 1 FROM difficulty_change_requests WHERE enrollment_id = $2 AND status = 'pending'
       ) RETURNING id`,
      [
        request.userId,
        enrollmentId,
        enrollment.language_id,
        enrollment.difficulty,
        requested,
        enrollment.current_chapter_number,
        body.reason?.trim().slice(0, 500) || null,
      ],
    );
    if (!created) {
      throw conflict(
        'already_pending',
        'You already have a pending difficulty change request for this language.',
      );
    }
    reply.code(201);
    return {
      success: true,
      message:
        'Your request has been submitted for admin review. Once approved, your roadmap will be updated from your current level forward.',
    };
  });

  app.post('/api/account/soft-delete', session, async (request) => {
    const user = await db.one('SELECT id, email, display_name FROM users WHERE id = $1', [request.userId]);
    await db.tx(async (q) => {
      await q('UPDATE users SET deleted_at = now(), fcm_token = NULL, updated_at = now() WHERE id = $1', [
        request.userId,
      ]);
      await q('UPDATE user_sessions SET revoked_at = now() WHERE user_id = $1 AND revoked_at IS NULL', [
        request.userId,
      ]);
    });
    background(() =>
      recordAudit(db, {
        actorUserId: request.userId,
        action: 'account.soft_deleted',
        targetType: 'user',
        targetId: request.userId,
        request,
      }),
    );
    if (user) {
      background(() =>
        mailer.sendSecurityAlert(
          { id: user.id, email: user.email, displayName: user.display_name },
          {
            eventTitle: 'Your Account Was Deactivated',
            eventDetail: 'Your OpenWord account has been paused and all sessions signed out. Contact support to restore it.',
          },
        ),
      );
    }
    return {
      success: true,
      message: 'Your account has been deactivated. Contact support or an admin anytime to restore it.',
    };
  });

  app.post('/api/account/hard-delete', session, async (request) => {
    const body = parseHardDelete(request);
    if (body.confirmationText.trim() !== 'DELETE') {
      throw badRequest(
        'confirmation_required',
        'Please type DELETE exactly to permanently delete your account.',
      );
    }
    const user = await db.one('SELECT id, email, display_name, password_hash, avatar_object_key FROM users WHERE id = $1', [
      request.userId,
    ]);
    if (!user) throw notFound('Account not found.');
    if (!(await bcrypt.compare(body.password, user.password_hash))) {
      throw unauthorized('wrong_password', 'Incorrect password. Permanent deletion cancelled.');
    }
    await recordAudit(db, {
      actorUserId: null,
      action: 'account.hard_deleted',
      targetType: 'user',
      targetId: 'anonymized',
      request,
    });
    await db.query('DELETE FROM users WHERE id = $1', [request.userId]);
    await avatars.deleteQuietly(user.avatar_object_key);
    if (user) {
      background(() =>
        mailer.sendSecurityAlert(
          { id: user.id, email: user.email, displayName: user.display_name },
          {
            eventTitle: 'Your OpenWord Account Was Permanently Deleted',
            eventDetail: 'Your account and associated personal data have been permanently deleted as requested.',
          },
          { skipLog: true },
        ),
      );
    }
    return {
      success: true,
      message: 'Your OpenWord account and all associated data have been permanently deleted.',
    };
  });
}
