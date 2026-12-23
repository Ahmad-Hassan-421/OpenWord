import { jsonb } from '../db.js';
import { CACHE_SCHEMA_VERSION, INITIAL_CHAPTERS, chapterPlan } from '../models.js';
import { tryParse } from '../schemaTypes.js';
import { trimWordSafe } from '../textNormalize.js';
import { isBlank } from '../util.js';
import { planChapters } from './chapters.js';
import { defaultLessonSlots } from './lessonSlots.js';

/** Placeholder titles that early versions stored for every lesson. */
export const isGenericTitle = (title) => /^(Foundation|Practice|Mastery) /.test(title);

/** A complete plan for a block of chapters that needs no AI. */
export function defaultUnitBlueprint({ languageName, difficultyTier }, blockStart, blockEnd) {
  return {
    blockStartChapter: blockStart,
    blockEndChapter: blockEnd,
    chapters: planChapters(languageName, difficultyTier, blockStart, blockEnd).map((chapter) => ({
      chapterNumber: chapter.chapterNumber,
      themeTitle: chapter.title,
      description: chapter.description,
      vocabCluster: [],
      lessons: defaultLessonSlots(
        chapter.chapterNumber,
        chapter.title,
        chapter.chapterType,
        chapter.cefrLevel,
      ).map(({ lessonNumber, title, microTopic, archetype }) => ({
        lessonNumber,
        title,
        microTopic,
        archetype,
        targetWords: [],
      })),
    })),
  };
}

export const insertChapters = (q, { enrollmentId, languageId }, chapters) =>
  q(
    `INSERT INTO chapters (id, enrollment_id, language_id, chapter_number, title, description,
       chapter_type, difficulty_tier, cefr_level, target_word_count_range)
     SELECT gen_random_uuid(), $1, $2, "chapterNumber", title, description,
       "chapterType", "difficultyTier", "cefrLevel", "targetWordCountRange"
     FROM jsonb_to_recordset($3::jsonb) AS plan("chapterNumber" int, title text, description text,
       "chapterType" text, "difficultyTier" text, "cefrLevel" text, "targetWordCountRange" text)`,
    [enrollmentId, languageId, jsonb(chapters)],
  );

/** Makes a language the learner's active one, enrolling them the first time. */
export async function activateLanguage(q, userId, language, difficulty) {
  await q('UPDATE user_language_enrollments SET is_active = false WHERE user_id = $1', [userId]);
  const [existing] = await q(
    `UPDATE user_language_enrollments SET is_active = true
     WHERE user_id = $1 AND language_id = $2 RETURNING id`,
    [userId, language.id],
  );
  if (existing) return;

  const [enrollment] = await q(
    `INSERT INTO user_language_enrollments (id, user_id, language_id, difficulty, total_chapters_unlocked)
     VALUES (gen_random_uuid(), $1, $2, $3, $4) RETURNING id`,
    [userId, language.id, difficulty, INITIAL_CHAPTERS],
  );
  await insertChapters(
    q,
    { enrollmentId: enrollment.id, languageId: language.id },
    planChapters(language.name, difficulty, 1, INITIAL_CHAPTERS),
  );
}

/** Replaces the plan from a chapter onward and leaves everything before it untouched. */
export async function regenerateForwardChapters(q, enrollment, difficulty, fromChapter, toChapter) {
  if (fromChapter > toChapter) return;
  await q('DELETE FROM chapters WHERE enrollment_id = $1 AND chapter_number >= $2', [
    enrollment.enrollmentId,
    fromChapter,
  ]);
  await insertChapters(
    q,
    enrollment,
    planChapters(enrollment.languageName, difficulty, fromChapter, toChapter),
  );
}

/** What a lesson should look like: the unit plan where it has something to say, else the default slot. */
function resolveLesson(slot, plan) {
  const plannedTitle = plan?.title.trim() ?? '';
  return {
    lessonNumber: slot.lessonNumber,
    sectionNumber: slot.sectionNumber,
    title: plannedTitle && !isGenericTitle(plannedTitle) ? trimWordSafe(plannedTitle, 44) : slot.title,
    microTopic: plan?.microTopic.trim() || slot.microTopic,
    archetype: slot.archetype,
    targetWords: plan?.targetWords.filter((it) => !isBlank(it)) ?? [],
  };
}

const isOutdated = (row) =>
  row.cache_schema_version < CACHE_SCHEMA_VERSION ||
  isBlank(row.micro_topic) ||
  row.lesson_archetype === 'MIXED_PRACTICE' ||
  isGenericTitle(row.title) ||
  row.title.startsWith('Level Checkpoint •');

const differsFrom = (row, lesson) =>
  row.title !== lesson.title ||
  row.micro_topic !== lesson.microTopic ||
  row.lesson_archetype !== lesson.archetype;

/**
 * Creates the 15 lessons of each chapter and brings old rows up to date. Progress is never touched,
 * and exercises are only dropped from unfinished lessons in an outdated format.
 */
async function syncLessons(q, chapters) {
  const rows = await q(
    `SELECT id, chapter_id, lesson_number, title, lesson_archetype, micro_topic, is_completed, cache_schema_version
     FROM lessons WHERE chapter_id = ANY($1::uuid[])`,
    [chapters.map((it) => it.id)],
  );
  const existing = new Map(rows.map((row) => [`${row.chapter_id}:${row.lesson_number}`, row]));
  const missing = [];
  const outdated = [];

  for (const chapter of chapters) {
    const plans = new Map(chapter.plannedLessons.map((it) => [it.lessonNumber, it]));
    const slots = defaultLessonSlots(
      chapter.chapter_number,
      chapter.title,
      chapter.chapter_type,
      chapter.cefr_level,
    );
    for (const slot of slots) {
      const plan = plans.get(slot.lessonNumber);
      const lesson = resolveLesson(slot, plan);
      const row = existing.get(`${chapter.id}:${slot.lessonNumber}`);
      if (!row) missing.push({ ...lesson, chapterId: chapter.id });
      else if (isOutdated(row) || (!row.is_completed && plan && differsFrom(row, lesson))) {
        outdated.push({ ...lesson, id: row.id });
      }
    }
  }

  if (missing.length > 0) {
    await q(
      `INSERT INTO lessons (id, chapter_id, section_number, lesson_number, title, focus_area,
         lesson_archetype, micro_topic, target_vocab_json, cache_schema_version)
       SELECT gen_random_uuid(), "chapterId", "sectionNumber", "lessonNumber", title, "microTopic",
         archetype, "microTopic", "targetWords", $2
       FROM jsonb_to_recordset($1::jsonb) AS plan("chapterId" uuid, "sectionNumber" int,
         "lessonNumber" int, title text, "microTopic" text, archetype text, "targetWords" jsonb)`,
      [jsonb(missing), CACHE_SCHEMA_VERSION],
    );
  }
  if (outdated.length > 0) {
    await q(
      `UPDATE lessons SET
         section_number = plan."sectionNumber", title = plan.title, focus_area = plan."microTopic",
         lesson_archetype = plan.archetype, micro_topic = plan."microTopic",
         target_vocab_json = CASE WHEN plan."targetWords" = '[]' THEN target_vocab_json ELSE plan."targetWords" END,
         exercises_json = CASE WHEN is_completed OR cache_schema_version >= $2 THEN exercises_json END,
         cache_schema_version = CASE WHEN is_completed THEN cache_schema_version ELSE GREATEST(cache_schema_version, $2) END
       FROM jsonb_to_recordset($1::jsonb) AS plan(id uuid, "sectionNumber" int, title text,
         "microTopic" text, archetype text, "targetWords" jsonb)
       WHERE lessons.id = plan.id`,
      [jsonb(outdated), CACHE_SCHEMA_VERSION],
    );
  }
}

const LESSON_CONTEXT_COLUMNS = 'id, chapter_number, title, description, chapter_type, cefr_level';

export function ensureLessons(db, chapterId) {
  return db.tx(async (q) => {
    const [chapter] = await q(
      `SELECT ${LESSON_CONTEXT_COLUMNS}, syllabus_metadata FROM chapters WHERE id = $1`,
      [chapterId],
    );
    const plannedLessons = tryParse(chapterPlan, chapter.syllabus_metadata)?.lessons ?? [];
    await syncLessons(q, [{ ...chapter, plannedLessons }]);
  });
}

export function applyUnitBlueprint(db, enrollmentId, blueprint) {
  return db.tx(async (q) => {
    const plans = new Map(blueprint.chapters.map((it) => [it.chapterNumber, it]));
    const rows = await q(
      `SELECT ${LESSON_CONTEXT_COLUMNS} FROM chapters
       WHERE enrollment_id = $1 AND chapter_number = ANY($2::int[])`,
      [enrollmentId, [...plans.keys()]],
    );
    const chapters = rows.map((row) => {
      const plan = plans.get(row.chapter_number);
      return {
        ...row,
        title: plan.themeTitle.trim().slice(0, 90) || row.title,
        description: plan.description.trim().slice(0, 220) || row.description,
        plan,
        plannedLessons: plan.lessons,
      };
    });
    await q(
      `UPDATE chapters SET
         title = CASE WHEN is_completed THEN chapters.title ELSE plan.title END,
         description = CASE WHEN is_completed THEN chapters.description ELSE plan.description END,
         syllabus_metadata = plan.plan
       FROM jsonb_to_recordset($1::jsonb) AS plan(id uuid, title text, description text, plan jsonb)
       WHERE chapters.id = plan.id`,
      [jsonb(chapters.map(({ id, title, description, plan }) => ({ id, title, description, plan })))],
    );
    await syncLessons(q, chapters);
  });
}
