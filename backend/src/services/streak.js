const pad = (n) => String(n).padStart(2, '0');

/** Returns the given IANA zone when the runtime knows it, otherwise UTC. */
export function resolveZone(timezone) {
  const zone = timezone?.trim();
  if (!zone) return 'UTC';
  try {
    new Intl.DateTimeFormat('en-US', { timeZone: zone });
    return zone;
  } catch {
    return 'UTC';
  }
}

/** Calendar date in a zone, as `YYYY-MM-DD`. Such strings compare correctly with `<` and `===`. */
export function todayIn(timezone, now = new Date()) {
  const parts = Object.fromEntries(
    new Intl.DateTimeFormat('en-US', {
      timeZone: resolveZone(timezone),
      calendar: 'gregory',
      numberingSystem: 'latn',
      year: 'numeric',
      month: 'numeric',
      day: 'numeric',
    })
      .formatToParts(now)
      .map(({ type, value }) => [type, value]),
  );
  return `${parts.year}-${pad(parts.month)}-${pad(parts.day)}`;
}

export function previousDay(date) {
  const day = new Date(`${date}T00:00:00Z`);
  day.setUTCDate(day.getUTCDate() - 1);
  return day.toISOString().slice(0, 10);
}

/** A streak survives until a whole calendar day passes without a lesson. */
export const isStreakExpired = (streak, lastDate, today) =>
  streak > 0 && lastDate != null && lastDate < previousDay(today);

export function nextStreak(streak, lastDate, today) {
  if (lastDate === today) return Math.max(streak, 1);
  return lastDate === previousDay(today) ? streak + 1 : 1;
}

export async function expireStreakIfMissed(db, userId) {
  const user = await db.one(
    'SELECT timezone, current_streak, last_lesson_completed_date FROM users WHERE id = $1',
    [userId],
  );
  if (user && isStreakExpired(user.current_streak, user.last_lesson_completed_date, todayIn(user.timezone))) {
    await resetStreak(db, userId, user.last_lesson_completed_date);
  }
}

/** Conditional on the date just read, so a lesson finished in the meantime is never wiped. */
export const resetStreak = (db, userId, lastDate) =>
  db.query(
    `UPDATE users SET current_streak = 0, updated_at = now()
     WHERE id = $1 AND last_lesson_completed_date = $2`,
    [userId, lastDate],
  );

/** Adds a finished lesson to the learner's streaks and XP, and returns the updated `users` row. */
export async function recordLessonCompletion(q, userId, { xpEarned, isPerfect, answerStreak }) {
  const [user] = await q('SELECT * FROM users WHERE id = $1 FOR UPDATE', [userId]);
  const today = todayIn(user.timezone);
  const currentStreak = nextStreak(user.current_streak, user.last_lesson_completed_date, today);
  const perfectStreak = isPerfect ? user.current_perfect_streak + 1 : 0;
  const [updated] = await q(
    `UPDATE users SET current_streak = $2, longest_streak = GREATEST(longest_streak, $2),
       last_lesson_completed_date = $3, total_xp = total_xp + $4,
       current_perfect_streak = $5, best_perfect_streak = GREATEST(best_perfect_streak, $5),
       best_answer_streak = GREATEST(best_answer_streak, $6), updated_at = now()
     WHERE id = $1 RETURNING *`,
    [userId, currentStreak, today, xpEarned, perfectStreak, answerStreak],
  );
  return updated;
}
