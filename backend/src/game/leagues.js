import { avatarForLeague, grantAvatars } from './avatars.js';

export const GROUP_SIZE = 15;
export const PROMOTED_PLACES = 4;
const WEEK_MS = 7 * 24 * 60 * 60_000;
const SETTLE_LOCK = 727002;

/** `minXp` is what a week in this league must bring before the top places can move up. */
export const LEAGUES = [
  { name: 'Bronze', minXp: 150 },
  { name: 'Silver', minXp: 250 },
  { name: 'Gold', minXp: 400 },
  { name: 'Sapphire', minXp: 600 },
  { name: 'Ruby', minXp: 850 },
  { name: 'Emerald', minXp: 1150 },
  { name: 'Diamond', minXp: 1500 },
];
const TOP_TIER = LEAGUES.length - 1;

/** The Monday (UTC) on which the current league week began, as `YYYY-MM-DD`. */
export function weekStart(now = new Date()) {
  const day = new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth(), now.getUTCDate()));
  day.setUTCDate(day.getUTCDate() - ((day.getUTCDay() + 6) % 7));
  return day.toISOString().slice(0, 10);
}
export const weekEnd = (start) => new Date(Date.parse(`${start}T00:00:00Z`) + WEEK_MS).toISOString();

/** The top places move up if they earned enough and stay if they did not. Everyone else moves down. */
export function outcomeOf({ tier, rank, xp }) {
  if (rank <= PROMOTED_PLACES) return tier < TOP_TIER && xp >= LEAGUES[tier].minXp ? 'promoted' : 'stayed';
  return tier > 0 ? 'demoted' : 'stayed';
}
const MOVE = { promoted: 1, stayed: 0, demoted: -1 };

/** Closes every group of a past week. Safe to call often and from several requests at once. */
export async function settleLeagues(db, now = new Date()) {
  const week = weekStart(now);
  const due = await db.one(
    'SELECT 1 FROM league_groups WHERE closed_at IS NULL AND week_start < $1 LIMIT 1',
    [week],
  );
  if (!due) return 0;
  return db.tx(async (q) => {
    await q('SELECT pg_advisory_xact_lock($1)', [SETTLE_LOCK]);
    const groups = await q(
      `UPDATE league_groups SET closed_at = now() WHERE closed_at IS NULL AND week_start < $1
       RETURNING id, tier`,
      [week],
    );
    for (const { id, tier } of groups) {
      const members = await q(
        'SELECT user_id, xp FROM league_members WHERE group_id = $1 ORDER BY xp DESC, last_xp_at, user_id',
        [id],
      );
      for (const [index, member] of members.entries()) {
        const rank = index + 1;
        const outcome = outcomeOf({ tier, rank, xp: member.xp });
        const nextTier = tier + MOVE[outcome];
        await q(
          'UPDATE league_members SET final_rank = $3, outcome = $4 WHERE group_id = $1 AND user_id = $2',
          [id, member.user_id, rank, outcome],
        );
        await q(
          `UPDATE users SET league_tier = $2, best_league_tier = GREATEST(best_league_tier, $2) WHERE id = $1`,
          [member.user_id, nextTier],
        );
        const gift = outcome === 'promoted' ? avatarForLeague(nextTier) : null;
        if (gift) await grantAvatars(q, member.user_id, [gift], 'league');
      }
    }
    return groups.length;
  });
}

/** Counts XP for this week. The first XP of a week puts the learner in a random open group of their league. */
export async function addLeagueXp(q, userId, xp, now = new Date()) {
  const week = weekStart(now);
  const [member] = await q(
    `UPDATE league_members SET xp = xp + $3, last_xp_at = now() WHERE user_id = $1 AND week_start = $2
     RETURNING group_id`,
    [userId, week, xp],
  );
  if (member) return;

  const [{ league_tier: tier }] = await q('SELECT league_tier FROM users WHERE id = $1', [userId]);
  const [open] = await q(
    `SELECT id FROM league_groups WHERE tier = $1 AND week_start = $2 AND member_count < $3
     ORDER BY random() LIMIT 1 FOR UPDATE SKIP LOCKED`,
    [tier, week, GROUP_SIZE],
  );
  const [group] = open
    ? await q('UPDATE league_groups SET member_count = member_count + 1 WHERE id = $1 RETURNING id', [
        open.id,
      ])
    : await q('INSERT INTO league_groups (tier, week_start, member_count) VALUES ($1, $2, 1) RETURNING id', [
        tier,
        week,
      ]);
  await q('INSERT INTO league_members (group_id, user_id, week_start, xp) VALUES ($1, $2, $3, $4)', [
    group.id,
    userId,
    week,
    xp,
  ]);
}

/** The learner's table for this week and the result of the last finished one that they have not seen. */
export async function leagueStatus(db, userId, now = new Date()) {
  const week = weekStart(now);
  const [user, rows, result] = await Promise.all([
    db.one('SELECT league_tier, best_league_tier FROM users WHERE id = $1', [userId]),
    db.query(
      `SELECT m.user_id, m.xp, u.username, u.display_name, u.avatar_url, u.current_streak,
         e.language_code, e.language_name, e.difficulty, e.current_chapter_number
       FROM league_members mine
         JOIN league_members m ON m.group_id = mine.group_id
         JOIN users u ON u.id = m.user_id AND u.deleted_at IS NULL
         LEFT JOIN LATERAL (
           SELECT l.code AS language_code, l.name AS language_name, e.difficulty, e.current_chapter_number
           FROM user_language_enrollments e JOIN languages l ON l.id = e.language_id
           WHERE e.user_id = u.id ORDER BY e.is_active DESC, e.created_at LIMIT 1
         ) e ON true
       WHERE mine.user_id = $1 AND mine.week_start = $2
       ORDER BY m.xp DESC, m.last_xp_at, m.user_id`,
      [userId, week],
    ),
    db.one(
      `SELECT g.tier, m.xp, m.final_rank, m.outcome, m.group_id FROM league_members m
         JOIN league_groups g ON g.id = m.group_id
       WHERE m.user_id = $1 AND m.outcome IS NOT NULL AND NOT m.is_seen
       ORDER BY m.week_start DESC LIMIT 1`,
      [userId],
    ),
  ]);
  const tier = user.league_tier;
  const nextTier = result ? result.tier + MOVE[result.outcome] : null;
  return {
    tier,
    name: LEAGUES[tier].name,
    bestTier: user.best_league_tier,
    leagues: LEAGUES.map((it, index) => ({ tier: index, ...it, giftAvatarId: avatarForLeague(index) })),
    groupSize: GROUP_SIZE,
    promotedPlaces: PROMOTED_PLACES,
    minXp: LEAGUES[tier].minXp,
    isTopLeague: tier === TOP_TIER,
    endsAt: weekEnd(week),
    members: rows.map((row, index) => ({
      rank: index + 1,
      username: row.username,
      displayName: row.display_name,
      avatarUrl: row.avatar_url,
      xp: row.xp,
      streak: row.current_streak,
      languageCode: row.language_code ?? '',
      languageName: row.language_name ?? '',
      difficulty: row.difficulty ?? '',
      chapterNumber: row.current_chapter_number ?? 1,
      isMe: row.user_id === userId,
    })),
    lastResult: result && {
      outcome: result.outcome,
      rank: result.final_rank,
      xp: result.xp,
      fromTier: result.tier,
      toTier: nextTier,
      fromName: LEAGUES[result.tier].name,
      toName: LEAGUES[nextTier].name,
      minXp: LEAGUES[result.tier].minXp,
      giftAvatarId: result.outcome === 'promoted' ? avatarForLeague(nextTier) : null,
    },
  };
}

export const markResultSeen = (db, userId) =>
  db.query(
    'UPDATE league_members SET is_seen = true WHERE user_id = $1 AND outcome IS NOT NULL AND NOT is_seen',
    [userId],
  );
