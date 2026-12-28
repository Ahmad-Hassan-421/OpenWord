import { log } from '../log.js';

/** Append-only audit logger. Never throws so business flows are never blocked by logging failures. */
export async function recordAudit(
  db,
  {
    actorUserId = null,
    action,
    targetType = null,
    targetId = null,
    outcome = 'success',
    request = null,
    metadata = {},
  },
) {
  try {
    const ip = request ? clientIpOf(request) : null;
    const userAgent = request?.headers?.['user-agent']?.slice(0, 200) ?? null;
    const requestId = request?.id ? String(request.id).slice(0, 64) : null;
    await db.query(
      `INSERT INTO audit_logs
         (actor_user_id, action, target_type, target_id, outcome, ip_address, user_agent, request_id, metadata_json)
       VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9::jsonb)`,
      [
        actorUserId,
        String(action).slice(0, 64),
        targetType ? String(targetType).slice(0, 40) : null,
        targetId ? String(targetId) : null,
        String(outcome).slice(0, 20),
        ip ? String(ip).slice(0, 64) : null,
        userAgent,
        requestId,
        JSON.stringify(metadata ?? {}),
      ],
    );
  } catch (error) {
    log.warn('Failed to write audit log entry.', error, { action });
  }
}

export function clientIpOf(request) {
  return (
    request.headers?.['x-forwarded-for']?.split(',').at(-1)?.trim() ||
    request.ip ||
    'unknown'
  );
}
