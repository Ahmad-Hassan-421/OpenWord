import { jsonb } from '../db.js';
import { OpenWordError } from '../errors.js';
import { log } from '../log.js';
import { CACHE_SCHEMA_VERSION, lessonPayload, unitBlueprint } from '../models.js';
import { list, integer, object, text, tryParse } from '../schemaTypes.js';
import { comparable, trimWordSafe } from '../textNormalize.js';
import { isBlank } from '../util.js';
import { planChapters } from './chapters.js';
import { lessonErrors, normalizeExercise } from './exerciseValidator.js';
import {
  MAX_SIBLING_OVERLAP,
  comparablePrompts,
  countRepeatedPrompts,
  overlapRatio,
  spoilerFreeGuide,
} from './lessonQuality.js';
import { explainMistakePrompt, extensionPrompt, lessonPrompt, unitBlueprintPrompt } from './prompts.js';
import { applyUnitBlueprint, defaultUnitBlueprint, isGenericTitle } from './store.js';

const BLOCK_SIZE = 10;
const MIN_EXERCISES = 6;
const MAX_ATTEMPTS = 3;

const explanationAnswer = object({ explanation: text('') });
const extensionAnswer = object({
  items: list(object({ chapterNumber: integer(), title: text(), description: text() })),
});

function parseJson(parse, raw) {
  try {
    return tryParse(parse, JSON.parse(raw));
  } catch {
    return null;
  }
}

const byNumber = (items, key) => new Map(items.map((it) => [it[key], it]));
const cleanWords = (words, max) =>
  words
    .map((it) => it.trim())
    .filter(Boolean)
    .slice(0, max);

/** Lets the AI rename and describe lessons, but never change how many there are or their archetypes. */
function mergeBlueprint(template, ai) {
  const aiChapters = byNumber(ai.chapters, 'chapterNumber');
  return {
    ...template,
    chapters: template.chapters.map((chapter) => {
      const aiChapter = aiChapters.get(chapter.chapterNumber);
      if (!aiChapter) return chapter;
      const aiLessons = byNumber(aiChapter.lessons, 'lessonNumber');
      return {
        chapterNumber: chapter.chapterNumber,
        themeTitle: trimWordSafe(aiChapter.themeTitle, 80) || chapter.themeTitle,
        description: trimWordSafe(aiChapter.description, 200) || chapter.description,
        vocabCluster: cleanWords(aiChapter.vocabCluster, 30),
        lessons: chapter.lessons.map((lesson) => {
          const aiLesson = aiLessons.get(lesson.lessonNumber);
          if (!aiLesson || isBlank(aiLesson.title) || isBlank(aiLesson.microTopic)) return lesson;
          const title = trimWordSafe(aiLesson.title, 44);
          return {
            ...lesson,
            title: isGenericTitle(title) ? lesson.title : title,
            microTopic: trimWordSafe(aiLesson.microTopic, 160),
            targetWords: cleanWords(aiLesson.targetWords, 6),
          };
        }),
      };
    }),
  };
}

const isStaleBlueprint = ({ chapters }) =>
  chapters.length === 0 ||
  chapters.some((chapter) =>
    chapter.lessons.some((it) => it.archetype === 'MIXED_PRACTICE' || isGenericTitle(it.title)),
  );

/** Plans units and writes lessons with Gemini, keeping results in the database for every learner. */
export class LessonGenerator {
  #inProgress = new Map();

  constructor(gemini, db) {
    this.gemini = gemini;
    this.db = db;
  }

  /**
   * Plans the ten chapters around this one together, so that their themes and vocabulary do not
   * overlap. Falls back to the built-in plan when the AI is unavailable.
   *
   * @param course {enrollmentId, languageCode, languageName, difficultyTier}
   */
  async ensureUnitBlueprint(course, chapterNumber) {
    const blockStart = Math.floor(Math.max(chapterNumber - 1, 0) / BLOCK_SIZE) * BLOCK_SIZE + 1;
    const blockKey = [CACHE_SCHEMA_VERSION, course.languageCode, course.difficultyTier, blockStart];
    const [stored, chapter] = await Promise.all([
      this.db.one(
        `SELECT blueprint_json FROM unit_blueprints WHERE cache_schema_version = $1
           AND language_code = $2 AND difficulty_tier = $3 AND block_start_chapter = $4`,
        blockKey,
      ),
      this.db.one(
        `SELECT syllabus_metadata IS NOT NULL AS is_planned FROM chapters
         WHERE enrollment_id = $1 AND chapter_number = $2`,
        [course.enrollmentId, chapterNumber],
      ),
    ]);
    const cached = tryParse(unitBlueprint, stored?.blueprint_json);
    if (cached && !isStaleBlueprint(cached)) {
      if (!chapter?.is_planned) await applyUnitBlueprint(this.db, course.enrollmentId, cached);
      return;
    }

    const blockEnd = blockStart + BLOCK_SIZE - 1;
    const template = defaultUnitBlueprint(course, blockStart, blockEnd);
    const planned = await this.#planUnit(course, template);
    if (planned) {
      await this.db.query(
        `INSERT INTO unit_blueprints (id, cache_schema_version, language_code, difficulty_tier,
           block_start_chapter, block_end_chapter, blueprint_json)
         VALUES (gen_random_uuid(), $1, $2, $3, $4, $5, $6)
         ON CONFLICT (cache_schema_version, language_code, difficulty_tier, block_start_chapter)
         DO UPDATE SET blueprint_json = EXCLUDED.blueprint_json`,
        [...blockKey, blockEnd, jsonb(planned)],
      );
    }
    await applyUnitBlueprint(this.db, course.enrollmentId, planned ?? template);
  }

  async #planUnit(course, template) {
    if (!this.gemini.isConfigured) return null;
    try {
      const raw = await this.gemini.generateJson(unitBlueprintPrompt(course, template), {
        useThinking: true,
        temperature: 0.5,
      });
      const plan = raw && parseJson(unitBlueprint, raw);
      if (plan) return mergeBlueprint(template, plan);
      log.warn('Gemini returned no usable unit plan; using the built-in plan.');
    } catch (error) {
      log.warn(`Unit planning failed; using the built-in plan. ${error.message}`);
    }
    return null;
  }

  /** Requests for a lesson that is already being written wait for that one. */
  getLesson(course, chapterId, lessonNumber) {
    const key = `${chapterId}:${lessonNumber}`;
    if (!this.#inProgress.has(key)) {
      const work = this.#loadOrWriteLesson(course, chapterId, lessonNumber);
      this.#inProgress.set(
        key,
        work.finally(() => this.#inProgress.delete(key)),
      );
    }
    return this.#inProgress.get(key);
  }

  async #loadOrWriteLesson(course, chapterId, lessonNumber) {
    const { chapter_number: chapterNumber } = await this.db.one(
      'SELECT chapter_number FROM chapters WHERE id = $1',
      [chapterId],
    );
    await this.ensureUnitBlueprint(course, chapterNumber);

    const row = await this.db.one(
      `SELECT l.*, c.title AS chapter_title, c.chapter_type, c.cefr_level, c.target_word_count_range
       FROM lessons l JOIN chapters c ON c.id = l.chapter_id
       WHERE l.chapter_id = $1 AND l.lesson_number = $2`,
      [chapterId, lessonNumber],
    );
    if (row.cache_schema_version >= CACHE_SCHEMA_VERSION) {
      const stored = tryParse(lessonPayload, row.exercises_json);
      if (stored?.exercises.length > 0) return stored;
    }

    const siblingPrompts = await this.#siblingPrompts(course.enrollmentId, chapterNumber, row.id);
    const cacheKey = [
      CACHE_SCHEMA_VERSION,
      course.languageCode,
      course.difficultyTier,
      row.cefr_level,
      chapterNumber,
      row.chapter_type,
      lessonNumber,
      row.lesson_archetype,
    ];
    const shared = await this.#sharedLesson(cacheKey, siblingPrompts);
    if (shared) {
      await this.#saveLesson(row.id, chapterId, shared);
      return shared;
    }

    const lesson = {
      ...course,
      chapterNumber,
      chapterTitle: row.chapter_title,
      chapterType: row.chapter_type,
      cefrLevel: row.cefr_level,
      wordCountRange: row.target_word_count_range,
      lessonNumber,
      lessonTitle: row.title,
      lessonArchetype: row.lesson_archetype,
      microTopic: row.micro_topic,
    };
    const payload = await this.#writeLesson(lesson, row.target_vocab_json, siblingPrompts);
    await this.db.query(
      `INSERT INTO lesson_cache (id, cache_schema_version, language_code, difficulty_tier, cefr_band,
         chapter_number, chapter_type, lesson_number, lesson_archetype, exercises_json)
       VALUES (gen_random_uuid(), $1, $2, $3, $4, $5, $6, $7, $8, $9) ON CONFLICT DO NOTHING`,
      [...cacheKey, jsonb(payload)],
    );
    await this.#saveLesson(row.id, chapterId, payload);
    return payload;
  }

  /** Prompts of the other lessons in this chapter and of the whole previous chapter. */
  async #siblingPrompts(enrollmentId, chapterNumber, lessonId) {
    const rows = await this.db.query(
      `SELECT l.exercises_json FROM lessons l JOIN chapters c ON c.id = l.chapter_id
       WHERE c.enrollment_id = $1 AND c.chapter_number IN ($2, $2 - 1) AND l.id <> $3
         AND l.cache_schema_version = $4 AND l.exercises_json IS NOT NULL`,
      [enrollmentId, chapterNumber, lessonId, CACHE_SCHEMA_VERSION],
    );
    return new Set(
      rows.flatMap((row) => comparablePrompts(tryParse(lessonPayload, row.exercises_json)?.exercises ?? [])),
    );
  }

  /** A lesson written earlier for another learner at the same place, unless this learner saw its content. */
  async #sharedLesson(cacheKey, siblingPrompts) {
    const row = await this.db.one(
      `SELECT exercises_json FROM lesson_cache WHERE cache_schema_version = $1 AND language_code = $2
         AND difficulty_tier = $3 AND cefr_band = $4 AND chapter_number = $5 AND chapter_type = $6
         AND lesson_number = $7 AND lesson_archetype = $8`,
      cacheKey,
    );
    const payload = tryParse(lessonPayload, row?.exercises_json);
    const isUsable =
      payload?.schemaVersion >= CACHE_SCHEMA_VERSION &&
      payload.exercises.some((ex) => ex.questionGuide) &&
      overlapRatio(comparablePrompts(payload.exercises), siblingPrompts) <= MAX_SIBLING_OVERLAP;
    return isUsable ? payload : null;
  }

  async #writeLesson(lesson, targetWords, siblingPrompts) {
    if (!this.gemini.isConfigured) {
      throw new OpenWordError(
        503,
        'GEMINI_UNCONFIGURED',
        'AI curriculum generator is not configured on the server (missing GEMINI_API_KEY).',
      );
    }

    const freshWords = targetWords.filter((word) => {
      const normalized = comparable(word);
      return normalized && !siblingPrompts.has(normalized);
    });
    let rejection = null;
    for (let attempt = 1; attempt <= MAX_ATTEMPTS; attempt += 1) {
      const raw = await this.gemini.generateJson(
        lessonPrompt(lesson, freshWords, [...siblingPrompts], rejection?.feedback),
        { temperature: 0.7 },
      );
      const payload = this.#normalizeLesson(raw && parseJson(lessonPayload, raw), lesson);
      rejection = this.#rejectionFor(payload, lesson, siblingPrompts);
      if (!rejection) return payload;
      log.warn(
        `Attempt ${attempt} at lesson ${lesson.lessonNumber} of chapter ${lesson.chapterNumber} (${lesson.languageCode}) was rejected: ${rejection.reason}`,
      );
    }
    throw new OpenWordError(
      502,
      'LESSON_GENERATION_INVALID',
      `Could not generate a unique lesson (${rejection.reason}). Please tap Retry.`,
    );
  }

  #normalizeLesson(payload, { languageCode, languageName }) {
    if (!payload) return null;
    return {
      ...payload,
      schemaVersion: CACHE_SCHEMA_VERSION,
      exercises: payload.exercises.map((raw, index) => {
        const ex = normalizeExercise(raw, languageCode);
        return {
          ...ex,
          id: ex.id.trim() || `ex_${index + 1}`,
          questionGuide: spoilerFreeGuide(ex, index, languageName),
        };
      }),
    };
  }

  /** Why a lesson cannot be used, and what to tell the AI about it. Null when it is fine. */
  #rejectionFor(payload, { languageCode, chapterNumber, microTopic }, siblingPrompts) {
    if (!payload || payload.exercises.length < MIN_EXERCISES) {
      return {
        reason: 'Gemini returned incomplete or malformed JSON.',
        feedback:
          'Your previous response did not parse cleanly or had fewer than 6 exercises. Return STRICT valid JSON with 6-7 distinct exercises.',
      };
    }

    const repeats = countRepeatedPrompts(payload.exercises);
    if (repeats > 0) {
      return {
        reason: `Generated lesson contained ${repeats} repeated practice prompt(s) inside itself.`,
        feedback:
          'Your previous response repeated identical practice prompts inside the same lesson. Make every practice exercise prompt unique.',
      };
    }

    const prompts = comparablePrompts(payload.exercises);
    const overlap = overlapRatio(prompts, siblingPrompts);
    if (overlap > MAX_SIBLING_OVERLAP) {
      const colliding = [...new Set(prompts.filter((it) => siblingPrompts.has(it)))].slice(0, 8);
      return {
        reason: `Generated lesson overlapped ${Math.floor(overlap * 100)}% with earlier lessons in Chapter ${chapterNumber}.`,
        feedback: `CRITICAL: These prompts already appeared in earlier lessons: [${colliding.join(' | ')}]. Replace ALL of them with brand-new sentences focused strictly on "${microTopic}".`,
      };
    }

    const errors = lessonErrors(payload, languageCode);
    if (errors.length === 0) return null;
    return {
      reason: errors[0],
      feedback: `CRITICAL VALIDATION ERRORS TO FIX: ${errors.slice(0, 4).join(' | ')}`,
    };
  }

  #saveLesson(lessonId, chapterId, payload) {
    return this.db.tx(async (q) => {
      await q('UPDATE lessons SET exercises_json = $2, cache_schema_version = $3 WHERE id = $1', [
        lessonId,
        jsonb(payload),
        CACHE_SCHEMA_VERSION,
      ]);
      await q('UPDATE chapters SET guidebook_json = $2 WHERE id = $1', [chapterId, jsonb(payload.guidebook)]);
    });
  }

  async explainMistake(mistake) {
    const { languageName, userAnswer, correctAnswer } = mistake;
    const grammarNote = isBlank(mistake.grammarNote) ? null : mistake.grammarNote;
    if (!this.gemini.isConfigured) {
      return (
        grammarNote ??
        `The expected answer is "${correctAnswer}". Compare word order, verb form, and particles with your response "${userAnswer}".`
      );
    }
    const raw = await this.gemini.generateJson(explainMistakePrompt(mistake));
    const explanation = raw && parseJson(explanationAnswer, raw)?.explanation.trim();
    return (
      explanation ||
      (grammarNote ??
        `Notice how "${correctAnswer}" fits the ${languageName} structure here—review the tense/word order vs. "${userAnswer}".`)
    );
  }

  async planExtension(options) {
    const { languageName, difficulty, startChapter, endChapter } = options;
    const plan = planChapters(languageName, difficulty, startChapter, endChapter);
    if (!this.gemini.isConfigured) return plan;
    const raw = await this.gemini.generateJson(extensionPrompt(options));
    const themes = byNumber((raw && parseJson(extensionAnswer, raw)?.items) || [], 'chapterNumber');
    return plan.map((chapter) => {
      const theme = themes.get(chapter.chapterNumber);
      if (!theme || isBlank(theme.title)) return chapter;
      return {
        ...chapter,
        title: theme.title.slice(0, 80),
        description: (theme.description.trim() || chapter.description).slice(0, 160),
      };
    });
  }
}
