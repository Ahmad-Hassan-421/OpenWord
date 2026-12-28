import { COMMENTARY } from '../course/commentary.js';
import { badRequest, forbidden, notFound } from '../errors.js';
import { settleLeagues } from '../game/leagues.js';
import { rewardLesson } from '../game/rewards.js';
import { findChapter, findEnrollment } from '../learners.js';
import { LESSONS_PER_CHAPTER } from '../models.js';
import { bodyParser, requireUuid } from '../requests.js';
import { flag, integer, text } from '../schemaTypes.js';
import { recordLessonCompletion } from '../services/streak.js';
import { clamp, isBlank } from '../util.js';
import { isLessonUnlocked } from './curriculum.js';

const parseCompletion = bodyParser({
  enrollmentId: text(),
  chapterNumber: integer(),
  lessonNumber: integer(),
  accuracy: integer(),
  maxAnswerStreakInLesson: integer(0),
  firstTryCorrectCount: integer(0),
  totalQuestionsCount: integer(0),
  isPerfectLesson: flag(false),
});
const parseMistake = bodyParser({
  languageName: text(),
  promptText: text(),
  userAnswer: text(),
  correctAnswer: text(),
  grammarNote: text(null),
});

function performanceTier(accuracy, isPerfect) {
  if (isPerfect) return 'PERFECT';
  if (accuracy >= 85) return 'SHARP';
  if (accuracy >= 65) return 'SOLID';
  return accuracy >= 40 ? 'SIDEWAYS' : 'WARMUP';
}

const pickRandom = (items) => items[Math.floor(Math.random() * items.length)];

function scoreLesson(body, chapterType) {
  const accuracy = clamp(body.accuracy, 0, 100);
  const isPerfect = body.isPerfectLesson || accuracy === 100;
  const answerStreak = Math.max(body.maxAnswerStreakInLesson, 0);
  const questions = Math.max(body.totalQuestionsCount, 1);
  const firstTry =
    body.totalQuestionsCount > 0 ? body.firstTryCorrectCount : Math.round((accuracy / 100) * questions);

  const baseXp = chapterType === 'grammar' ? 20 : 15;
  const streakBonusXp = Math.min(answerStreak, 12);
  const perfectBonusXp = isPerfect ? 15 : Math.floor(accuracy / 12);
  return {
    accuracy,
    isPerfect,
    answerStreak,
    questions,
    firstTryCorrect: clamp(firstTry, 0, questions),
    baseXp,
    streakBonusXp,
    perfectBonusXp,
    xpEarned: baseXp + streakBonusXp + perfectBonusXp,
  };
}

/** Moves forward only when the learner finished the lesson they were on, not when repeating one. */
function nextPosition(enrollment, chapterNumber, lessonNumber) {
  const current = {
    chapter: enrollment.current_chapter_number,
    lesson: enrollment.current_lesson_number,
  };
  if (chapterNumber !== current.chapter || lessonNumber < current.lesson) return current;
  if (lessonNumber < LESSONS_PER_CHAPTER) return { chapter: chapterNumber, lesson: lessonNumber + 1 };
  return chapterNumber < enrollment.total_chapters_unlocked
    ? { chapter: chapterNumber + 1, lesson: 1 }
    : { chapter: chapterNumber, lesson: LESSONS_PER_CHAPTER };
}

export function lessonRoutes(app, { db, course, session }) {
  app.post('/api/lessons/complete', session, async (request, reply) => {
    const { userId } = request;
    const idempotencyKey = String(request.headers['idempotency-key'] ?? '').trim().slice(0, 128);
    if (idempotencyKey) {
      const existing = await db.one(
        `SELECT status_code, response_body FROM idempotency_keys
         WHERE user_id = $1 AND idempotency_key = $2 AND route = '/api/lessons/complete' AND expires_at > now()`,
        [userId, idempotencyKey],
      );
      if (existing) return reply.code(existing.status_code).send(existing.response_body);
    }
    const body = parseCompletion(request);
    const { chapterNumber, lessonNumber } = body;
    const enrollmentId = requireUuid(body.enrollmentId, 'Invalid enrollmentId');
    if (lessonNumber < 1 || lessonNumber > LESSONS_PER_CHAPTER) {
      throw badRequest('invalid_lesson', `Lesson number must be 1..${LESSONS_PER_CHAPTER}`);
    }
    const [owned, found] = await Promise.all([
      findEnrollment(db, enrollmentId, userId),
      findChapter(db, enrollmentId, chapterNumber),
    ]);
    if (!owned || !found) throw notFound('Enrollment or chapter not found');

    await Promise.all([course.ensureLessons(db, owned.language_code, found), settleLeagues(db)]);
    const score = scoreLesson(body, found.chapter_type);

    const { chapter, position, user, isMilestone, rewards } = await db.tx(async (q) => {
      const [enrollment] = await q('SELECT * FROM user_language_enrollments WHERE id = $1 FOR UPDATE', [
        enrollmentId,
      ]);
      const [lesson] = await q(
        'SELECT lesson_number, is_completed FROM lessons WHERE chapter_id = $1 AND lesson_number = $2',
        [found.id, lessonNumber],
      );
      if (!lesson || !isLessonUnlocked(lesson, chapterNumber, enrollment)) {
        throw forbidden('lesson_locked', 'Finish the lessons before this one first.');
      }
      const isFirstTime = !lesson.is_completed;
      await q(
        `UPDATE lessons SET is_completed = true, best_accuracy = GREATEST(best_accuracy, $3), completed_at = now()
         WHERE chapter_id = $1 AND lesson_number = $2`,
        [found.id, lessonNumber, score.accuracy],
      );
      if (isFirstTime)
        await q('UPDATE users SET lessons_completed = lessons_completed + 1 WHERE id = $1', [userId]);
      const [updatedChapter] = await q(
        `UPDATE chapters SET lessons_completed_count = done.count, is_completed = done.count >= $2,
           total_questions_answered = total_questions_answered + $3,
           total_correct_first_try = total_correct_first_try + $4
         FROM (SELECT COUNT(*)::int AS count FROM lessons WHERE chapter_id = $1 AND is_completed) AS done
         WHERE id = $1 RETURNING chapters.*`,
        [found.id, LESSONS_PER_CHAPTER, score.questions, score.firstTryCorrect],
      );
      const next = nextPosition(enrollment, chapterNumber, lessonNumber);
      await q(
        `UPDATE user_language_enrollments SET current_chapter_number = $2, current_lesson_number = $3,
           language_xp = language_xp + $4
         WHERE id = $1`,
        [enrollmentId, next.chapter, next.lesson, score.xpEarned],
      );
      const learner = await recordLessonCompletion(q, userId, score);
      return {
        chapter: updatedChapter,
        position: next,
        user: learner,
        rewards: await rewardLesson(q, {
          userId,
          isFirstTime,
          xpEarned: score.xpEarned,
          user: learner,
          completedChapter: updatedChapter.is_completed ? chapterNumber : null,
          enrollmentId,
        }),
        isMilestone: updatedChapter.is_completed && chapterNumber >= enrollment.total_chapters_unlocked,
      };
    });

    const tier = performanceTier(score.accuracy, score.isPerfect);
    const efficiency = Math.round((chapter.total_correct_first_try * 100) / chapter.total_questions_answered);
    const responsePayload = {
      xpEarned: score.xpEarned,
      baseXp: score.baseXp,
      streakBonusXp: score.streakBonusXp,
      perfectBonusXp: score.perfectBonusXp,
      currentStreak: user.current_streak,
      longestStreak: user.longest_streak,
      totalXp: user.total_xp,
      chapterCompleted: chapter.is_completed,
      reachedChapterMilestone: isMilestone ? chapterNumber : null,
      nextChapterNumber: position.chapter,
      nextLessonNumber: position.lesson,
      isPerfectLesson: score.isPerfect,
      maxAnswerStreakInLesson: score.answerStreak,
      currentPerfectStreak: user.current_perfect_streak,
      bestPerfectStreak: user.best_perfect_streak,
      bestAnswerStreak: user.best_answer_streak,
      chapterEfficiencyPercent: clamp(efficiency, 0, 100),
      lessonsCompletedInChapter: chapter.lessons_completed_count,
      accuracyPercent: score.accuracy,
      performanceTier: tier,
      commentaryMessage: pickRandom(COMMENTARY[tier]),
      rewards,
    };
    if (idempotencyKey) {
      await db
        .query(
          `INSERT INTO idempotency_keys (user_id, idempotency_key, route, status_code, response_body, expires_at)
           VALUES ($1, $2, '/api/lessons/complete', 200, $3::jsonb, now() + interval '24 hours')
           ON CONFLICT (user_id, idempotency_key, route) DO NOTHING`,
          [userId, idempotencyKey, JSON.stringify(responsePayload)],
        )
        .catch(() => {});
    }
    return responsePayload;
  });

  /** Kept under its old address for apps before v3. The lessons bring their own explanations now. */
  app.post('/api/ai/explain', session, async (request) => {
    const { correctAnswer, grammarNote } = parseMistake(request);
    const note = isBlank(grammarNote) ? 'Compare it with your answer word by word.' : grammarNote;
    return { explanation: `The right answer is “${correctAnswer}”. ${note}` };
  });
}
