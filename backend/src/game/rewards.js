import { awardAchievements } from './achievements.js';
import { addPuzzlePieces, avatarsForStreak, findAvatar, grantAvatars } from './avatars.js';
import { addLeagueXp } from './leagues.js';

const GIFT_STREAK_DAYS = new Set([3, 5, 10, 25, 50]);

/** A gift box holds either puzzle pieces or bonus XP; which one is only seen when it is opened. */
export function randomGiftContent(random = Math.random) {
  return random() < 0.6
    ? { kind: 'pieces', amount: 2 + Math.floor(random() * 2) }
    : { kind: 'xp', amount: 25 + 5 * Math.floor(random() * 8) };
}

const toGift = (row) => ({ id: row.id, title: row.title, reason: row.reason });

export async function giveGift(q, userId, { key, title, reason, content = randomGiftContent() }) {
  const [row] = await q(
    `INSERT INTO user_gifts (user_id, gift_key, title, reason, kind, amount) VALUES ($1, $2, $3, $4, $5, $6)
     ON CONFLICT (user_id, gift_key) DO NOTHING RETURNING id, title, reason`,
    [userId, key, title, reason, content.kind, content.amount],
  );
  return row ? toGift(row) : null;
}

const toAvatarCard = (id) => {
  const { name, rarity, unlock } = findAvatar(id);
  return { id, name, rarity, unlock };
};

/** Everything a finished lesson brings besides its XP. Only the first time counts for pieces and gifts. */
export async function rewardLesson(
  q,
  { userId, isFirstTime, xpEarned, user, completedChapter, enrollmentId },
) {
  await addLeagueXp(q, userId, xpEarned);
  const pieces = isFirstTime ? await addPuzzlePieces(q, userId, 1) : { puzzle: null, unlocked: [] };
  const streakAvatars = await grantAvatars(q, userId, avatarsForStreak(user.current_streak), 'streak');

  const gifts = [];
  if (isFirstTime && completedChapter) {
    gifts.push(
      await giveGift(q, userId, {
        key: `chapter:${enrollmentId}:${completedChapter}`,
        title: 'Level gift',
        reason: `You completed Level ${completedChapter}`,
      }),
    );
  }
  if (GIFT_STREAK_DAYS.has(user.current_streak)) {
    gifts.push(
      await giveGift(q, userId, {
        key: `streak:${user.current_streak}`,
        title: 'Streak gift',
        reason: `${user.current_streak} days in a row`,
      }),
    );
  }
  return {
    puzzle: pieces.puzzle,
    newAvatars: [...pieces.unlocked, ...streakAvatars].map(toAvatarCard),
    achievements: await awardAchievements(q, userId),
    gifts: gifts.filter(Boolean),
  };
}

export const unopenedGifts = async (db, userId) =>
  (
    await db.query(
      'SELECT id, title, reason FROM user_gifts WHERE user_id = $1 AND opened_at IS NULL ORDER BY created_at',
      [userId],
    )
  ).map(toGift);

/** Opens a gift once. Returns null when it is not there or was opened before. */
export const openGift = (db, userId, giftId) =>
  db.tx(async (q) => {
    const [gift] = await q(
      `UPDATE user_gifts SET opened_at = now() WHERE id = $1 AND user_id = $2 AND opened_at IS NULL
       RETURNING kind, amount`,
      [giftId, userId],
    );
    if (!gift) return null;
    let { kind, amount } = gift;
    let pieces = { puzzle: null, unlocked: [] };
    if (kind === 'pieces') {
      pieces = await addPuzzlePieces(q, userId, amount);
      // Every puzzle is finished, so the box holds XP instead.
      if (!pieces.puzzle) [kind, amount] = ['xp', amount * 15];
    }
    if (kind === 'xp') {
      await q('UPDATE users SET total_xp = total_xp + $2, updated_at = now() WHERE id = $1', [
        userId,
        amount,
      ]);
      await addLeagueXp(q, userId, amount);
    }
    return {
      kind,
      amount,
      puzzle: pieces.puzzle,
      newAvatars: pieces.unlocked.map(toAvatarCard),
      achievements: await awardAchievements(q, userId),
    };
  });
