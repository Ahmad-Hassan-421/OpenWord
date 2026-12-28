import { LEAGUES } from './leagues.js';

/**
 * `[code, title, description, rarity, statistic, goal]`. An achievement is earned once and kept, also
 * when the statistic falls again later. Codes are stored, so they must never be renamed.
 */
const DEFINITIONS = [
  ['first_steps', 'First Steps', 'Finish your first lesson', 'common', 'lessons', 1],
  ['lessons_10', 'Warmed Up', 'Finish 10 lessons', 'common', 'lessons', 10],
  ['lessons_50', 'Steady Explorer', 'Finish 50 lessons', 'uncommon', 'lessons', 50],
  ['lessons_250', 'Trail Veteran', 'Finish 250 lessons', 'rare', 'lessons', 250],
  ['lessons_1000', 'Thousand Lessons', 'Finish 1,000 lessons', 'epic', 'lessons', 1000],
  ['lessons_5000', 'The Whole Map', 'Finish 5,000 lessons', 'legendary', 'lessons', 5000],
  ['chapter_1', 'Level Up', 'Complete a level', 'common', 'chapters', 1],
  ['chapter_10', 'Unit Master', 'Complete 10 levels', 'uncommon', 'chapters', 10],
  ['chapter_50', 'Deep Traveller', 'Complete 50 levels', 'rare', 'chapters', 50],
  ['chapter_100', 'Century of Levels', 'Complete 100 levels', 'epic', 'chapters', 100],
  ['chapter_500', 'Course Conqueror', 'Complete 500 levels', 'legendary', 'chapters', 500],
  ['streak_3', 'Spark', 'Learn 3 days in a row', 'common', 'streak', 3],
  ['streak_7', 'Week of Fire', 'Learn 7 days in a row', 'uncommon', 'streak', 7],
  ['streak_30', 'Unbroken Month', 'Learn 30 days in a row', 'rare', 'streak', 30],
  ['streak_100', 'Hundred Nights', 'Learn 100 days in a row', 'epic', 'streak', 100],
  ['streak_365', 'Year of Atlas', 'Learn 365 days in a row', 'legendary', 'streak', 365],
  ['perfect_1', 'Flawless', 'Finish a lesson without a mistake', 'common', 'perfectRun', 1],
  ['perfect_5', 'Untouchable', '5 perfect lessons in a row', 'rare', 'perfectRun', 5],
  ['perfect_15', 'Diamond Mind', '15 perfect lessons in a row', 'legendary', 'perfectRun', 15],
  ['combo_10', 'On a Roll', '10 right answers in a row', 'uncommon', 'answerStreak', 10],
  ['xp_1000', 'Rising Star', 'Earn 1,000 XP', 'uncommon', 'totalXp', 1000],
  ['xp_10000', 'Supernova', 'Earn 10,000 XP', 'epic', 'totalXp', 10_000],
  ['xp_100000', 'Galaxy Brain', 'Earn 100,000 XP', 'legendary', 'totalXp', 100_000],
  ['avatars_1', 'Puzzle Solver', 'Finish your first avatar puzzle', 'common', 'puzzles', 1],
  ['avatars_10', 'Collector', 'Own 10 extra avatars', 'rare', 'avatars', 10],
  ['avatars_42', 'Full Gallery', 'Own every avatar', 'legendary', 'avatars', 42],
  ['league_silver', 'Climber', 'Reach the Silver League', 'uncommon', 'league', 1],
  ['league_gold', 'Golden Trail', 'Reach the Gold League', 'rare', 'league', 2],
  ['league_diamond', 'Diamond Legend', 'Reach the Diamond League', 'legendary', 'league', 6],
  ['languages_3', 'Polyglot', 'Finish a lesson in 3 languages', 'rare', 'languages', 3],
  ['first_post', 'Hello, World', 'Share a post with the community', 'common', 'posts', 1],
  ['likes_50', 'Crowd Favourite', 'Get 50 likes on your posts', 'epic', 'likes', 50],
  // Added in v3.2.0
  ['lessons_5', 'Getting Rolling', 'Finish 5 lessons', 'common', 'lessons', 5],
  ['lessons_100', 'Centurion', 'Finish 100 lessons', 'rare', 'lessons', 100],
  ['chapter_5', 'Trail Blazer', 'Complete 5 levels', 'uncommon', 'chapters', 5],
  ['chapter_25', 'Quarter Century', 'Complete 25 levels', 'rare', 'chapters', 25],
  ['streak_14', 'Two-Week Spark', 'Learn 14 days in a row', 'uncommon', 'streak', 14],
  ['streak_60', 'Unstoppable', 'Learn 60 days in a row', 'epic', 'streak', 60],
  ['perfect_3', 'Sharp Mind', '3 perfect lessons in a row', 'uncommon', 'perfectRun', 3],
  ['combo_25', 'Unbreakable Flow', '25 right answers in a row', 'rare', 'answerStreak', 25],
  ['xp_500', 'First Spark XP', 'Earn 500 XP', 'common', 'totalXp', 500],
  ['xp_5000', 'Star Explorer', 'Earn 5,000 XP', 'rare', 'totalXp', 5000],
  ['languages_2', 'Bilingual Path', 'Finish a lesson in 2 languages', 'uncommon', 'languages', 2],
  ['languages_5', 'World Speaker', 'Finish a lesson in 5 languages', 'epic', 'languages', 5],
];

export const ACHIEVEMENTS = DEFINITIONS.map(([code, title, description, rarity, stat, goal]) => ({
  code,
  title,
  description,
  rarity,
  stat,
  goal,
}));
const BY_CODE = new Map(ACHIEVEMENTS.map((it) => [it.code, it]));
export const findAchievement = (code) => BY_CODE.get(code) ?? null;

async function statistics(q, userId) {
  const [row] = await q(
    `SELECT u.lessons_completed AS lessons, u.longest_streak AS streak,
       u.best_perfect_streak AS "perfectRun", u.best_answer_streak AS "answerStreak",
       u.total_xp AS "totalXp", u.best_league_tier AS league,
       (SELECT COUNT(*)::int FROM chapters c JOIN user_language_enrollments e ON e.id = c.enrollment_id
         WHERE e.user_id = u.id AND c.is_completed) AS chapters,
       (SELECT COUNT(DISTINCT e.language_id)::int FROM chapters c
         JOIN user_language_enrollments e ON e.id = c.enrollment_id
         WHERE e.user_id = u.id AND c.lessons_completed_count > 0) AS languages,
       (SELECT COUNT(*)::int FROM user_avatars a WHERE a.user_id = u.id AND a.unlocked_at IS NOT NULL) AS avatars,
       (SELECT COUNT(*)::int FROM user_avatars a WHERE a.user_id = u.id AND a.unlocked_at IS NOT NULL
         AND a.source = 'puzzle') AS puzzles,
       (SELECT COUNT(*)::int FROM posts p WHERE p.user_id = u.id AND p.deleted_at IS NULL) AS posts,
       (SELECT COALESCE(SUM(p.like_count), 0)::int FROM posts p WHERE p.user_id = u.id) AS likes
     FROM users u WHERE u.id = $1`,
    [userId],
  );
  return row;
}

const toCard = ({ code, title, description, rarity }) => ({ code, title, description, rarity });

/** Awards what the learner has reached by now and returns only what is new. */
export async function awardAchievements(q, userId) {
  const stats = await statistics(q, userId);
  const reached = ACHIEVEMENTS.filter((it) => stats[it.stat] >= it.goal).map((it) => it.code);
  if (reached.length === 0) return [];
  const rows = await q(
    `INSERT INTO user_achievements (user_id, code) SELECT $1, unnest($2::text[])
     ON CONFLICT DO NOTHING RETURNING code`,
    [userId, reached],
  );
  const added = new Set(rows.map((it) => it.code));
  return ACHIEVEMENTS.filter((it) => added.has(it.code)).map(toCard);
}

/** All achievements with progress, and how many learners have each one. */
export async function achievementList(db, userId) {
  const query = (sql, params) => db.query(sql, params);
  const [stats, earned, shares] = await Promise.all([
    statistics(query, userId),
    query('SELECT code, unlocked_at FROM user_achievements WHERE user_id = $1', [userId]),
    query(
      `SELECT code, COUNT(*)::float / GREATEST((SELECT COUNT(*) FROM users WHERE onboarding_completed), 1) AS share
       FROM user_achievements GROUP BY code`,
    ),
  ]);
  const earnedAt = new Map(earned.map((it) => [it.code, it.unlocked_at]));
  const shareOf = new Map(shares.map((it) => [it.code, it.share]));
  return ACHIEVEMENTS.map((it) => ({
    ...toCard(it),
    goal: it.goal,
    progress: earnedAt.has(it.code) ? it.goal : Math.min(stats[it.stat], it.goal),
    unlockedAt: earnedAt.get(it.code) ?? null,
    ownedByPercent: Math.min(Math.round((shareOf.get(it.code) ?? 0) * 1000) / 10, 100),
  }));
}

export async function earnedAchievements(db, userId) {
  const rows = await db.query(
    'SELECT code FROM user_achievements WHERE user_id = $1 ORDER BY unlocked_at DESC',
    [userId],
  );
  return rows
    .map((it) => findAchievement(it.code))
    .filter(Boolean)
    .map(toCard);
}

export const leagueName = (tier) => LEAGUES[tier]?.name ?? LEAGUES[0].name;
