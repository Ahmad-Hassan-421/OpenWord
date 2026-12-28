import { notFound } from '../errors.js';
import { bodyParser, requireUuid, toInt } from '../requests.js';
import { text } from '../schemaTypes.js';
import { recordAudit } from '../services/audit.js';
import { clamp } from '../util.js';
import { DIFFICULTY_REQUEST_SELECT } from './profile.js';

const parseDecision = bodyParser({ adminNote: text(null) });

export function adminRoutes(app, { db, course, email, push, avatars, background, admin }) {
  const requestId = (request) => requireUuid(request.params.id, 'Invalid request ID');
  const targetUserId = (request) => requireUuid(request.params.id, 'Invalid user ID');
  const success = (message) => ({ success: true, message });

  /** Runs a statement ending in RETURNING and answers 404 when it matched nothing. */
  async function changeOne(sql, params, missingMessage) {
    const row = await db.one(sql, params);
    if (!row) throw notFound(missingMessage);
    return row;
  }

  app.get('/api/admin/difficulty-requests', admin, async (request) => {
    const status = String(request.query.status ?? 'pending').toLowerCase();
    const search = String(request.query.search ?? '').trim().slice(0, 80);
    const page = Math.max(toInt(request.query.page) ?? 1, 1);
    const pageSize = clamp(toInt(request.query.pageSize) ?? 25, 1, 100);
    const likePattern = search ? `%${search}%` : null;
    const rows = await db.query(
      `${DIFFICULTY_REQUEST_SELECT}
       WHERE (CASE $1::text WHEN 'archived' THEN r.deleted_at IS NOT NULL
         WHEN 'all' THEN r.deleted_at IS NULL
         ELSE r.deleted_at IS NULL AND r.status = $1 END)
         AND ($4::text IS NULL OR u.email ILIKE $4 OR u.username ILIKE $4 OR u.display_name ILIKE $4 OR l.name ILIKE $4)
       ORDER BY r.created_at DESC LIMIT $2 OFFSET $3::bigint`,
      [status, pageSize + 1, (page - 1) * pageSize, likePattern],
    );
    return { items: rows.slice(0, pageSize), page, pageSize, hasMore: rows.length > pageSize };
  });

  app.get('/api/admin/audit-logs', admin, async (request) => {
    const limit = clamp(toInt(request.query.limit) ?? 50, 1, 100);
    const offset = Math.max(toInt(request.query.offset) ?? 0, 0);
    const rows = await db.query(
      `SELECT id, actor_user_id AS "actorUserId", action, target_type AS "targetType",
         target_id AS "targetId", outcome, ip_address AS "ipAddress", request_id AS "requestId",
         metadata_json AS "metadata", created_at AS "createdAt"
       FROM audit_logs ORDER BY created_at DESC LIMIT $1 OFFSET $2::bigint`,
      [limit + 1, offset],
    );
    return { items: rows.slice(0, limit), hasMore: rows.length > limit };
  });

  const decide = (q, request, status) =>
    q(
      `UPDATE difficulty_change_requests SET status = $2, admin_note = $3, reviewed_by = $4, reviewed_at = now()
       WHERE id = $1 AND status = 'pending' RETURNING enrollment_id, requested_difficulty`,
      [requestId(request), status, parseDecision(request).adminNote?.trim() || null, request.userId],
    ).then(([row]) => {
      if (!row) throw notFound('Pending request not found.');
      return row;
    });

  app.post('/api/admin/difficulty-requests/:id/approve', admin, async (request) => {
    const id = requestId(request);
    const plan = await db.tx(async (q) => {
      const decision = await decide(q, request, 'approved');
      const difficulty = decision.requested_difficulty;
      const [target] = await q(
        `UPDATE user_language_enrollments e SET difficulty = $2 FROM users u, languages l
         WHERE e.id = $1 AND u.id = e.user_id AND l.id = e.language_id
         RETURNING e.id AS "enrollmentId", e.language_id AS "languageId", l.name AS "languageName",
           l.code AS "languageCode",
           e.current_chapter_number AS "fromChapter",
           u.id AS "userId", u.email, u.display_name AS "displayName"`,
        [decision.enrollment_id, difficulty],
      );
      const toChapter = await course.changeDifficulty(q, target, difficulty, target.fromChapter);
      return { ...target, toChapter, newDifficulty: difficulty };
    });

    const { languageName, newDifficulty, fromChapter } = plan;
    background(() =>
      recordAudit(db, {
        actorUserId: request.userId,
        action: 'admin.difficulty_approved',
        targetType: 'difficulty_request',
        targetId: id,
        request,
        metadata: { languageName, newDifficulty, fromChapter },
      }),
    );
    background(async () => {
      await email.sendDifficultyApproved(
        { id: plan.userId, email: plan.email, displayName: plan.displayName },
        plan,
      );
      await push.sendToUser(
        plan.userId,
        'OpenWord Difficulty Updated',
        `Your ${languageName} roadmap is now ${newDifficulty} from Level ${fromChapter} onward!`,
      );
    });
    return success(
      `Approved! ${languageName} updated to ${newDifficulty} from Level ${fromChapter} forward.`,
    );
  });

  app.post('/api/admin/difficulty-requests/:id/reject', admin, async (request) => {
    const id = requestId(request);
    await db.tx((q) => decide(q, request, 'rejected'));
    background(() =>
      recordAudit(db, {
        actorUserId: request.userId,
        action: 'admin.difficulty_rejected',
        targetType: 'difficulty_request',
        targetId: id,
        request,
      }),
    );
    return success('Request rejected.');
  });

  app.post('/api/admin/difficulty-requests/:id/soft-delete', admin, async (request) => {
    const id = requestId(request);
    await changeOne(
      'UPDATE difficulty_change_requests SET deleted_at = now() WHERE id = $1 RETURNING id',
      [id],
      'Request not found.',
    );
    background(() =>
      recordAudit(db, {
        actorUserId: request.userId,
        action: 'admin.difficulty_archived',
        targetType: 'difficulty_request',
        targetId: id,
        request,
      }),
    );
    return success('Request archived.');
  });

  app.post('/api/admin/difficulty-requests/:id/restore', admin, async (request) => {
    const id = requestId(request);
    await changeOne(
      'UPDATE difficulty_change_requests SET deleted_at = NULL WHERE id = $1 RETURNING id',
      [id],
      'Request not found.',
    );
    background(() =>
      recordAudit(db, {
        actorUserId: request.userId,
        action: 'admin.difficulty_restored',
        targetType: 'difficulty_request',
        targetId: id,
        request,
      }),
    );
    return success('Request restored.');
  });

  app.delete('/api/admin/difficulty-requests/:id/purge', admin, async (request) => {
    const id = requestId(request);
    await changeOne(
      'DELETE FROM difficulty_change_requests WHERE id = $1 RETURNING id',
      [id],
      'Request not found.',
    );
    background(() =>
      recordAudit(db, {
        actorUserId: request.userId,
        action: 'admin.difficulty_purged',
        targetType: 'difficulty_request',
        targetId: id,
        request,
      }),
    );
    return success('Request permanently purged.');
  });

  app.get('/api/admin/users/archived', admin, () =>
    db.query(
      `SELECT id, email, display_name AS "displayName", username, total_xp AS "totalXp",
         current_streak AS "currentStreak", deleted_at AS "deletedAt"
       FROM users WHERE deleted_at IS NOT NULL ORDER BY deleted_at DESC`,
    ),
  );

  app.post('/api/admin/users/:id/restore', admin, async (request) => {
    const uid = targetUserId(request);
    await changeOne(
      'UPDATE users SET deleted_at = NULL, updated_at = now() WHERE id = $1 RETURNING id',
      [uid],
      'User not found.',
    );
    background(() =>
      recordAudit(db, {
        actorUserId: request.userId,
        action: 'admin.user_restored',
        targetType: 'user',
        targetId: uid,
        request,
      }),
    );
    return success('User account restored.');
  });

  app.delete('/api/admin/users/:id/purge', admin, async (request) => {
    const uid = targetUserId(request);
    const deleted = await changeOne(
      'DELETE FROM users WHERE id = $1 RETURNING avatar_object_key',
      [uid],
      'User not found.',
    );
    await avatars.deleteQuietly(deleted.avatar_object_key);
    background(() =>
      recordAudit(db, {
        actorUserId: request.userId,
        action: 'admin.user_purged',
        targetType: 'user',
        targetId: 'anonymized',
        request,
      }),
    );
    return success('User permanently purged.');
  });
}
