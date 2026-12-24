import { chapterGuidebook } from '../course/lessonBuilder.js';
import { PACK_SIZE } from '../course/store.js';
import { badRequest, notFound } from '../errors.js';
import { findChapter, findEnrollment } from '../learners.js';
import { LESSONS_PER_CHAPTER } from '../models.js';
import { requireUuid, toInt } from '../requests.js';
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

export function isLessonUnlocked(lesson, chapterNumber, enrollment) {
  if (chapterNumber !== enrollment.current_chapter_number) {
    return chapterNumber < enrollment.current_chapter_number;
  }
  return lesson.lesson_number <= enrollment.current_lesson_number || lesson.is_completed;
}

/** What the lessons of a learner's course have in common. */
const courseOf = (enrollment) => ({
  enrollmentId: enrollment.id,
  languageCode: enrollment.language_code,
  languageName: enrollment.language_name,
  nativeName: enrollment.native_name,
  isRtl: enrollment.is_rtl,
  ttsLocale: enrollment.tts_locale,
  difficulty: enrollment.difficulty,
});

function requireChapterNumber(params) {
  const chapterNumber = toInt(params.chapterNumber);
  if (chapterNumber === null) throw badRequest('invalid_chapter', 'Invalid chapterNumber');
  return chapterNumber;
}

export function curriculumRoutes(app, { db, course, session }) {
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
    const { enrollment, chapter } = await loadChapter(request, 'Chapter not found');
    const chapterNumber = chapter.chapter_number;
    await course.ensureLessons(db, enrollment.language_code, chapter);
    const content = await course.library.chapter(enrollment.language_code, chapter.ladder_number);
    const rows = await db.query(
      `SELECT id, section_number, lesson_number, title, focus_area, lesson_archetype, micro_topic,
         is_completed, best_accuracy
       FROM lessons WHERE chapter_id = $1 ORDER BY lesson_number`,
      [chapter.id],
    );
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
      guidebook: chapterGuidebook(content, enrollment.language_code),
    };
  });

  app.get('/api/lessons/:enrollmentId/:chapterNumber/:lessonNumber', session, async (request) => {
    requireUuid(request.params.enrollmentId, 'Invalid enrollmentId');
    requireChapterNumber(request.params);
    const lessonNumber = toInt(request.params.lessonNumber);
    if (!(lessonNumber >= 1 && lessonNumber <= LESSONS_PER_CHAPTER)) {
      throw badRequest('invalid_lesson', `Lesson number must be 1..${LESSONS_PER_CHAPTER}`);
    }
    const { enrollment, chapter } = await loadChapter(request, 'Chapter or enrollment not found');
    return course.getLesson(courseOf(enrollment), chapter, lessonNumber);
  });

  /** Ten chapters of lessons at once. The app keeps them, so learning works without waiting or a connection. */
  app.get('/api/course/:enrollmentId/pack', session, async (request, reply) => {
    const enrollmentId = requireUuid(request.params.enrollmentId, 'Invalid enrollmentId');
    const from = Math.max(toInt(request.query.from) ?? 1, 1);
    const [enrollment, chapters] = await Promise.all([
      findEnrollment(db, enrollmentId, request.userId),
      db.query(
        `SELECT chapter_number, ladder_number FROM chapters
         WHERE enrollment_id = $1 AND chapter_number >= $2 ORDER BY chapter_number LIMIT $3`,
        [enrollmentId, from, PACK_SIZE],
      ),
    ]);
    if (!enrollment) throw notFound('Enrollment not found');
    const packed = await course.lessonPack(courseOf(enrollment), chapters);
    return reply.header('content-encoding', 'gzip').type('application/json; charset=utf-8').send(packed);
  });
}
