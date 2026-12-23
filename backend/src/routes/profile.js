import bcrypt from 'bcryptjs';
import { badRequest, conflict, notFound, unauthorized } from '../errors.js';
import { accountSnapshot, findEnrollment } from '../learners.js';
import { bodyParser, requireDifficulty, requireUuid } from '../requests.js';
import { flag, text } from '../schemaTypes.js';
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

export function profileRoutes(app, { db, avatars, session }) {
  /** Points the user at a new avatar and returns the storage key of the one it replaces. */
  const replaceAvatar = (userId, { publicUrl = null, objectKey = null } = {}) =>
    db.tx(async (q) => {
      const [previous] = await q('SELECT avatar_object_key FROM users WHERE id = $1 FOR UPDATE', [userId]);
      await q('UPDATE users SET avatar_url = $2, avatar_object_key = $3, updated_at = now() WHERE id = $1', [
        userId,
        publicUrl,
        objectKey,
      ]);
      return previous.avatar_object_key;
    });

  app.post('/api/profile/avatar', session, async (request) => {
    const { bytes, contentType } = await readAvatar(request);
    const uploaded = await avatars.upload(request.userId, bytes, contentType);
    const previousKey = await replaceAvatar(request.userId, uploaded);
    if (previousKey !== uploaded.objectKey) await avatars.deleteQuietly(previousKey);
    const { user, enrollments, activeEnrollment } = await accountSnapshot(db, request.userId);
    return { avatarUrl: uploaded.publicUrl, user, enrollments, activeEnrollment };
  });

  app.delete('/api/profile/avatar', session, async (request) => {
    await avatars.deleteQuietly(await replaceAvatar(request.userId));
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

    if (body.resetAvatarToDefault) await avatars.deleteQuietly(await replaceAvatar(request.userId));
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
    const user = await db.one('SELECT password_hash FROM users WHERE id = $1', [request.userId]);
    if (!user) throw notFound('User not found');
    if (!(await bcrypt.compare(body.currentPassword, user.password_hash))) {
      throw unauthorized('wrong_password', 'Current password is incorrect.');
    }
    await db.query('UPDATE users SET password_hash = $2, updated_at = now() WHERE id = $1', [
      request.userId,
      await hashPassword(body.newPassword),
    ]);
    return { success: true, message: 'Password updated successfully.' };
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
    await db.query(
      'UPDATE users SET deleted_at = now(), fcm_token = NULL, updated_at = now() WHERE id = $1',
      [request.userId],
    );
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
    const user = await db.one('SELECT password_hash, avatar_object_key FROM users WHERE id = $1', [
      request.userId,
    ]);
    if (!user) throw notFound('Account not found.');
    if (!(await bcrypt.compare(body.password, user.password_hash))) {
      throw unauthorized('wrong_password', 'Incorrect password. Permanent deletion cancelled.');
    }
    await db.query('DELETE FROM users WHERE id = $1', [request.userId]);
    await avatars.deleteQuietly(user.avatar_object_key);
    return {
      success: true,
      message: 'Your OpenWord account and all associated data have been permanently deleted.',
    };
  });
}
