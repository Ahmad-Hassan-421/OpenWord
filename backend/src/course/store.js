import { gzip } from 'node:zlib';
import { promisify } from 'node:util';
import { jsonb } from '../db.js';
import { buildLesson, lessonRows } from './lessonBuilder.js';

const compress = promisify(gzip);
/** Chapters that the app downloads at once and keeps, also for learning without a connection. */
export const PACK_SIZE = 10;

const insertChapters = (q, { enrollmentId, languageId }, chapters) =>
  q(
    `INSERT INTO chapters (id, enrollment_id, language_id, chapter_number, ladder_number, title, description,
       chapter_type, difficulty_tier, cefr_level, target_word_count_range)
     SELECT gen_random_uuid(), $1, $2, "chapterNumber", "ladderNumber", title, description,
       "chapterType", "difficultyTier", "cefrLevel", "targetWordCountRange"
     FROM jsonb_to_recordset($3::jsonb) AS plan("chapterNumber" int, "ladderNumber" int, title text,
       description text, "chapterType" text, "difficultyTier" text, "cefrLevel" text, "targetWordCountRange" text)`,
    [enrollmentId, languageId, jsonb(chapters)],
  );

const setChapterCount = (q, enrollmentId, count) =>
  q(
    'UPDATE user_language_enrollments SET total_chapters_unlocked = $2, current_lesson_number = 1 WHERE id = $1',
    [enrollmentId, count],
  );

/** Drops null, false and empty fields, which the app fills in itself. Makes a download three times smaller. */
const withoutDefaults = (key, value) =>
  value === null || value === false || value === '' || (Array.isArray(value) && value.length === 0)
    ? undefined
    : value;

/** What a learner's course is made of: rows for their progress, and lessons from the stored library. */
export function createCourseStore(library) {
  /** Makes a language the learner's active one, enrolling them the first time. */
  async function activateLanguage(q, userId, language, difficulty) {
    await q('UPDATE user_language_enrollments SET is_active = false WHERE user_id = $1', [userId]);
    const [existing] = await q(
      `UPDATE user_language_enrollments SET is_active = true
       WHERE user_id = $1 AND language_id = $2 RETURNING id`,
      [userId, language.id],
    );
    if (existing) return;

    const chapters = library.outline(language.code, difficulty);
    const [enrollment] = await q(
      `INSERT INTO user_language_enrollments (id, user_id, language_id, difficulty, total_chapters_unlocked)
       VALUES (gen_random_uuid(), $1, $2, $3, $4) RETURNING id`,
      [userId, language.id, difficulty, chapters.length],
    );
    await insertChapters(q, { enrollmentId: enrollment.id, languageId: language.id }, chapters);
  }

  /**
   * Continues a course at another difficulty: everything before `fromChapter` stays, and the new level
   * follows from its own beginning, without chapters that the learner has had already.
   */
  async function changeDifficulty(q, { enrollmentId, languageId, languageCode }, difficulty, fromChapter) {
    await q('DELETE FROM chapters WHERE enrollment_id = $1 AND chapter_number >= $2', [
      enrollmentId,
      fromChapter,
    ]);
    const kept = await q('SELECT ladder_number FROM chapters WHERE enrollment_id = $1', [enrollmentId]);
    const known = new Set(kept.map((it) => it.ladder_number));
    const chapters = library
      .outline(languageCode, difficulty)
      .filter((it) => !known.has(it.ladderNumber))
      .map((it, i) => ({ ...it, chapterNumber: fromChapter + i }));
    await insertChapters(q, { enrollmentId, languageId }, chapters);
    const last = fromChapter - 1 + chapters.length;
    await setChapterCount(q, enrollmentId, last);
    return last;
  }

  /** Gives every enrollment without chapters its course. Used when the whole course was replaced. */
  async function fillEmptyEnrollments(q) {
    const enrollments = await q(
      `SELECT e.id AS "enrollmentId", e.language_id AS "languageId", e.difficulty, l.code
       FROM user_language_enrollments e JOIN languages l ON l.id = e.language_id
       WHERE NOT EXISTS (SELECT 1 FROM chapters c WHERE c.enrollment_id = e.id)`,
    );
    for (const enrollment of enrollments) {
      const chapters = library.outline(enrollment.code, enrollment.difficulty);
      await insertChapters(q, enrollment, chapters);
      await setChapterCount(q, enrollment.enrollmentId, chapters.length);
    }
  }

  /** Creates the ten lesson rows of a chapter the first time it is opened. */
  async function ensureLessons(db, languageCode, chapter) {
    const existing = await db.one('SELECT COUNT(*) AS count FROM lessons WHERE chapter_id = $1', [
      chapter.id,
    ]);
    const rows = lessonRows(await library.chapter(languageCode, chapter.ladder_number));
    if (existing.count >= rows.length) return;
    await db.query(
      `INSERT INTO lessons (id, chapter_id, section_number, lesson_number, title, focus_area,
         lesson_archetype, micro_topic)
       SELECT gen_random_uuid(), $1, "sectionNumber", "lessonNumber", title, "microTopic", archetype, "microTopic"
       FROM jsonb_to_recordset($2::jsonb) AS plan("sectionNumber" int, "lessonNumber" int, title text,
         "microTopic" text, archetype text)
       ON CONFLICT (chapter_id, lesson_number) DO NOTHING`,
      [chapter.id, jsonb(rows)],
    );
  }

  const lessonOf = (course, content, chapterNumber, lessonNumber) => {
    const row = lessonRows(content)[lessonNumber - 1];
    const { guidebook, exercises } = buildLesson(content, course, lessonNumber);
    return {
      enrollmentId: course.enrollmentId,
      languageCode: course.languageCode,
      languageName: course.languageName,
      nativeName: course.nativeName,
      isRtl: course.isRtl,
      ttsLocale: course.ttsLocale,
      difficulty: course.difficulty,
      chapterNumber,
      chapterTitle: content.title,
      chapterType: content.g?.new ? 'grammar' : 'standard',
      cefrLevel: content.cefr,
      lessonNumber,
      sectionNumber: row.sectionNumber,
      lessonTitle: row.title,
      focusArea: row.microTopic,
      lessonArchetype: row.archetype,
      microTopic: row.microTopic,
      guidebook,
      exercises,
    };
  };

  async function getLesson(course, chapter, lessonNumber) {
    const content = await library.chapter(course.languageCode, chapter.ladder_number);
    return lessonOf(course, content, chapter.chapter_number, lessonNumber);
  }

  /** Every lesson of up to ten chapters as gzipped JSON. */
  async function lessonPack(course, chapters) {
    const lessons = [];
    for (const chapter of chapters) {
      const content = await library.chapter(course.languageCode, chapter.ladder_number);
      for (const { lessonNumber } of lessonRows(content)) {
        lessons.push(
          JSON.stringify(lessonOf(course, content, chapter.chapter_number, lessonNumber), withoutDefaults),
        );
      }
      // Lets other requests through while a pack is put together.
      await new Promise(setImmediate);
    }
    return compress(`{"lessons":[${lessons.join(',')}]}`);
  }

  return {
    library,
    activateLanguage,
    changeDifficulty,
    fillEmptyEnrollments,
    ensureLessons,
    getLesson,
    lessonPack,
  };
}
