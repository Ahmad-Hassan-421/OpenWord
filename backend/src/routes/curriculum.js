import { ensureLessons } from '../curriculum/store.js';
import { badRequest, geminiRateLimit, notFound } from '../errors.js';
import { findChapter, findEnrollment } from '../learners.js';
import { log } from '../log.js';
import { CACHE_SCHEMA_VERSION, LESSONS_PER_CHAPTER, guidebook } from '../models.js';
import { requireUuid, toInt } from '../requests.js';
import { tryParse } from '../schemaTypes.js';
import { clamp } from '../util.js';

const MAX_PAGE_SIZE = 150;

const toChapterSummary = (row, currentChapter) => ({
  id: row.id,
  chapterNumber: row.chapter_number,
  title: row.title,
  description: row.description,
  chapterType: row.chapter_type,
  difficultyTier: row.difficulty_tier,
  cefrLevel: row.cefr_level,
  targetWordCountRange: row.target_word_count_range,
  isCompleted: row.is_completed,
  lessonsCompletedCount: row.lessons_completed_count,
  totalQuestionsAnswered: row.total_questions_answered,
  totalCorrectFirstTry: row.total_correct_first_try,
  isUnlocked: row.chapter_number <= currentChapter || row.is_completed,
});

function isLessonUnlocked(lesson, chapterNumber, enrollment) {
  if (chapterNumber !== enrollment.current_chapter_number) {
    return chapterNumber < enrollment.current_chapter_number;
  }
  return lesson.lesson_number <= enrollment.current_lesson_number || lesson.is_completed;
}

/** What the lesson generator needs to know about a learner's course. */
export const courseOf = (enrollment) => ({
  enrollmentId: enrollment.id,
  languageCode: enrollment.language_code,
  languageName: enrollment.language_name,
  difficultyTier: enrollment.difficulty,
  introducedVocab: enrollment.introduced_vocab_json,
});

function requireChapterNumber(params) {
  const chapterNumber = toInt(params.chapterNumber);
  if (chapterNumber === null) throw badRequest('invalid_chapter', 'Invalid chapterNumber');
  return chapterNumber;
}

export function curriculumRoutes(app, { db, lessons, background, session }) {
  async function loadChapter(request, notFoundMessage) {
    const enrollmentId = requireUuid(request.params.enrollmentId, 'Invalid enrollmentId');
    const chapterNumber = requireChapterNumber(request.params);
    const [enrollment, chapter] = await Promise.all([
      findEnrollment(db, enrollmentId, request.userId),
      findChapter(db, enrollmentId, chapterNumber),
    ]);
    if (!enrollment || !chapter) throw notFound(notFoundMessage);
    return { enrollment, chapter };
  }

  app.get('/api/curriculum/:enrollmentId/chapters', session, async (request) => {
    const enrollmentId = requireUuid(request.params.enrollmentId, 'Invalid enrollmentId');
    const { query } = request;
    const limit = clamp(toInt(query.pageSize) ?? toInt(query.limit) ?? 10, 1, MAX_PAGE_SIZE);
    const requestedPage = toInt(query.page);
    const offset =
      requestedPage === null
        ? Math.max(toInt(query.offset) ?? 0, 0)
        : (Math.max(requestedPage, 1) - 1) * limit;

    const [enrollment, rows] = await Promise.all([
      findEnrollment(db, enrollmentId, request.userId),
      db.query(
        `SELECT * FROM chapters WHERE enrollment_id = $1 ORDER BY chapter_number LIMIT $2 OFFSET $3::bigint`,
        [enrollmentId, limit, offset],
      ),
    ]);
    if (!enrollment) throw notFound('Enrollment not found');
    return {
      enrollmentId,
      languageCode: enrollment.language_code,
      languageName: enrollment.language_name,
      nativeName: enrollment.native_name,
      isRtl: enrollment.is_rtl,
      difficulty: enrollment.difficulty,
      currentChapterNumber: enrollment.current_chapter_number,
      currentLessonNumber: enrollment.current_lesson_number,
      totalChaptersUnlocked: enrollment.total_chapters_unlocked,
      offset,
      limit,
      page: Math.floor(offset / limit) + 1,
      pageSize: limit,
      hasMore: offset + rows.length < enrollment.total_chapters_unlocked,
      chapters: rows.map((row) => toChapterSummary(row, enrollment.current_chapter_number)),
    };
  });

  app.get('/api/curriculum/:enrollmentId/chapters/:chapterNumber', session, async (request) => {
    const { enrollment, chapter: found } = await loadChapter(request, 'Chapter not found');
    const chapterNumber = found.chapter_number;
    await lessons.ensureUnitBlueprint(courseOf(enrollment), chapterNumber);
    await ensureLessons(db, found.id);

    const [chapter, rows] = await Promise.all([
      findChapter(db, enrollment.id, chapterNumber),
      db.query(
        `SELECT id, section_number, lesson_number, title, focus_area, lesson_archetype, micro_topic,
           is_completed, best_accuracy
         FROM lessons WHERE chapter_id = $1 ORDER BY lesson_number`,
        [found.id],
      ),
    ]);
    return {
      chapter: toChapterSummary(chapter, enrollment.current_chapter_number),
      lessons: rows.map((row) => ({
        id: row.id,
        sectionNumber: row.section_number,
        lessonNumber: row.lesson_number,
        title: row.title,
        focusArea: row.focus_area,
        lessonArchetype: row.lesson_archetype,
        microTopic: row.micro_topic,
        isCompleted: row.is_completed,
        bestAccuracy: row.best_accuracy,
        isUnlocked: isLessonUnlocked(row, chapterNumber, enrollment),
      })),
      guidebook: tryParse(guidebook, chapter.guidebook_json) ?? {
        summary: `${chapter.description} Complete all 3 sections (15 lessons) to master Level ${chapterNumber}.`,
        rules: [],
      },
    };
  });

  /** Writes the next lesson while the learner does this one, so that it opens without a wait. */
  function prefetchNextLesson(course, chapterId, lessonNumber) {
    if (lessonNumber > LESSONS_PER_CHAPTER) return;
    background(async () => {
      const pending = await db.one(
        `SELECT 1 FROM lessons WHERE chapter_id = $1 AND lesson_number = $2
           AND (exercises_json IS NULL OR cache_schema_version < $3)`,
        [chapterId, lessonNumber, CACHE_SCHEMA_VERSION],
      );
      if (!pending) return;
      await lessons.getLesson(course, chapterId, lessonNumber);
      log.info(`Prepared lesson ${lessonNumber} ahead of time.`);
    });
  }

  app.get('/api/lessons/:enrollmentId/:chapterNumber/:lessonNumber', session, async (request) => {
    requireUuid(request.params.enrollmentId, 'Invalid enrollmentId');
    requireChapterNumber(request.params);
    const lessonNumber = toInt(request.params.lessonNumber);
    if (!(lessonNumber >= 1 && lessonNumber <= LESSONS_PER_CHAPTER)) {
      throw badRequest('invalid_lesson', 'Lesson number must be 1..15');
    }
    const { enrollment, chapter } = await loadChapter(request, 'Chapter or enrollment not found');
    // Lets the app's cooldown screen be tested without using up the real quota.
    if (String(request.query.mockQuota).toLowerCase() === 'true') throw geminiRateLimit(45);

    await ensureLessons(db, chapter.id);
    const course = courseOf(enrollment);
    const payload = await lessons.getLesson(course, chapter.id, lessonNumber);
    prefetchNextLesson(course, chapter.id, lessonNumber + 1);

    const lesson = await db.one(
      `SELECT l.section_number, l.title, l.focus_area, l.lesson_archetype, l.micro_topic, c.title AS chapter_title
       FROM lessons l JOIN chapters c ON c.id = l.chapter_id
       WHERE l.chapter_id = $1 AND l.lesson_number = $2`,
      [chapter.id, lessonNumber],
    );
    return {
      enrollmentId: enrollment.id,
      languageCode: enrollment.language_code,
      languageName: enrollment.language_name,
      nativeName: enrollment.native_name,
      isRtl: enrollment.is_rtl,
      ttsLocale: enrollment.tts_locale,
      difficulty: enrollment.difficulty,
      chapterNumber: chapter.chapter_number,
      chapterTitle: lesson.chapter_title,
      chapterType: chapter.chapter_type,
      cefrLevel: chapter.cefr_level,
      lessonNumber,
      sectionNumber: lesson.section_number,
      lessonTitle: lesson.title,
      focusArea: lesson.focus_area,
      lessonArchetype: lesson.lesson_archetype,
      microTopic: lesson.micro_topic,
      guidebook: payload.guidebook,
      exercises: payload.exercises,
    };
  });
}
