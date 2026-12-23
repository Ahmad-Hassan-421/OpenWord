import { notFound } from './errors.js';
import { expireStreakIfMissed } from './services/streak.js';

const ENROLLMENT_SELECT = `
  SELECT e.*, l.code AS language_code, l.name AS language_name, l.native_name, l.is_rtl, l.tts_locale
  FROM user_language_enrollments e JOIN languages l ON l.id = e.language_id`;

const toUser = (row) => ({
  id: row.id,
  email: row.email,
  displayName: row.display_name,
  username: row.username,
  avatarUrl: row.avatar_url,
  role: row.role,
  timezone: row.timezone,
  currentStreak: row.current_streak,
  longestStreak: row.longest_streak,
  currentPerfectStreak: row.current_perfect_streak,
  bestPerfectStreak: row.best_perfect_streak,
  bestAnswerStreak: row.best_answer_streak,
  lastLessonCompletedDate: row.last_lesson_completed_date,
  totalXp: row.total_xp,
  onboardingCompleted: row.onboarding_completed,
  privacyPolicyAcceptedAt: row.privacy_policy_accepted_at,
  privacyPolicyVersion: row.privacy_policy_version,
});

const toEnrollment = (row) => ({
  id: row.id,
  languageId: row.language_id,
  languageCode: row.language_code,
  languageName: row.language_name,
  nativeName: row.native_name,
  isRtl: row.is_rtl,
  ttsLocale: row.tts_locale,
  difficulty: row.difficulty,
  currentChapterNumber: row.current_chapter_number,
  currentLessonNumber: row.current_lesson_number,
  totalChaptersUnlocked: row.total_chapters_unlocked,
  languageXp: row.language_xp,
  isActive: row.is_active,
});

/** The account state the app keeps on screen. `token` is only filled in when a session starts. */
export async function accountSnapshot(db, userId, token = '') {
  await expireStreakIfMissed(db, userId);
  const [user, rows] = await Promise.all([
    db.one('SELECT * FROM users WHERE id = $1 AND deleted_at IS NULL', [userId]),
    db.query(`${ENROLLMENT_SELECT} WHERE e.user_id = $1 ORDER BY e.created_at`, [userId]),
  ]);
  if (!user) throw notFound('User not found', 'user_not_found');
  const enrollments = rows.map(toEnrollment);
  return {
    token,
    user: toUser(user),
    enrollments,
    activeEnrollment: enrollments.find((it) => it.isActive) ?? enrollments[0] ?? null,
  };
}

/** A learner's own enrollment with its language columns, or null. */
export const findEnrollment = (db, enrollmentId, userId) =>
  db.one(`${ENROLLMENT_SELECT} WHERE e.id = $1 AND e.user_id = $2`, [enrollmentId, userId]);

export const findChapter = (db, enrollmentId, chapterNumber) =>
  db.one('SELECT * FROM chapters WHERE enrollment_id = $1 AND chapter_number = $2', [
    enrollmentId,
    chapterNumber,
  ]);
