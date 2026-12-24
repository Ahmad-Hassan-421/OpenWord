import { forbidden } from '../errors.js';
import { ownsAvatar } from '../game/avatars.js';

/** Points the user at a new avatar and returns the storage key of the uploaded photo it replaces. */
export const replaceAvatar = (db, userId, { publicUrl = null, objectKey = null } = {}) =>
  db.tx(async (q) => {
    const [previous] = await q('SELECT avatar_object_key FROM users WHERE id = $1 FOR UPDATE', [userId]);
    await q('UPDATE users SET avatar_url = $2, avatar_object_key = $3, updated_at = now() WHERE id = $1', [
      userId,
      publicUrl,
      objectKey,
    ]);
    return previous.avatar_object_key;
  });

/** Refuses the address of one of our own avatars that the learner has not unlocked. */
export async function requireUnlockedAvatar(db, userId, avatarUrl) {
  const id = /\/avatars\/(\d+)\.webp$/.exec(avatarUrl ?? '')?.[1];
  if (id && !(await ownsAvatar(db, userId, Number(id)))) {
    throw forbidden('avatar_locked', 'You have not unlocked this avatar yet.');
  }
}
