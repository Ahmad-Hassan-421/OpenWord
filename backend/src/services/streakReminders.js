import { log } from '../log.js';
import { NOTIFICATION_CHANNELS } from './push.js';
import { isStreakExpired, resetStreak, todayIn } from './streak.js';

/** Resets missed streaks and reminds everyone who has not finished a lesson today, once per day. */
export async function sendStreakReminders({ db, email, push, jwt = null, publicUrl = '' }) {
  const users = await db.query(
    `SELECT u.id, u.email, u.display_name, u.timezone, u.current_streak, u.last_lesson_completed_date,
       e.language_name, e.current_chapter_number,
       COALESCE(p.streak_emails, true) AS streak_emails,
       COALESCE(p.streak_pushes, true) AS streak_pushes
     FROM users u
       LEFT JOIN notification_preferences p ON p.user_id = u.id
       LEFT JOIN LATERAL (
         SELECT l.name AS language_name, e.current_chapter_number
         FROM user_language_enrollments e JOIN languages l ON l.id = e.language_id
         WHERE e.user_id = u.id ORDER BY e.is_active DESC, e.created_at LIMIT 1
       ) e ON true
     WHERE u.onboarding_completed AND u.deleted_at IS NULL`,
  );
  const summary = { usersEvaluated: users.length, streaksReset: 0, remindersSent: 0, pushSent: 0 };

  for (const user of users) {
    const today = todayIn(user.timezone);
    const lastDate = user.last_lesson_completed_date;
    let currentStreak = user.current_streak;
    if (isStreakExpired(currentStreak, lastDate, today)) {
      await resetStreak(db, user.id, lastDate);
      currentStreak = 0;
      summary.streaksReset += 1;
    }
    if (lastDate === today) continue;

    const alreadyReminded = await db.one(
      `SELECT 1 FROM email_logs WHERE user_id = $1 AND email_type = 'streak_reminder' AND sent_date = $2 LIMIT 1`,
      [user.id, today],
    );
    if (alreadyReminded) continue;

    const languageName = user.language_name ?? 'OpenWord';
    const currentLevel = user.current_chapter_number ?? 1;
    const unsubscribeUrl =
      jwt && publicUrl
        ? `${publicUrl}/api/unsubscribe?token=${encodeURIComponent(jwt.generateUnsubscribeToken(user.id))}`
        : null;

    let emailed = false;
    if (user.streak_emails) {
      emailed = await email.sendStreakReminder(
        { id: user.id, email: user.email, displayName: user.display_name },
        { displayName: user.display_name, currentStreak, languageName, currentLevel, unsubscribeUrl },
        today,
      );
    }

    let pushed = false;
    if (user.streak_pushes) {
      const title = currentStreak > 0 ? `Protect your ${currentStreak}-day streak!` : 'Time for OpenWord!';
      const body = `Complete 1 quick lesson in ${languageName} (Level ${currentLevel}) before midnight.`;
      pushed = await push.sendToUser(user.id, title, body, {
        channelId: NOTIFICATION_CHANNELS.STREAKS,
        route: 'home',
      });
      await db
        .query(
          `INSERT INTO in_app_notifications (user_id, category, title, body, deep_link)
           VALUES ($1, 'streak', $2, $3, 'home')`,
          [user.id, title, body],
        )
        .catch(() => {});
    }

    if (emailed) summary.remindersSent += 1;
    if (pushed) summary.pushSent += 1;
  }

  log.info('Streak reminders finished.', summary);
  return summary;
}
