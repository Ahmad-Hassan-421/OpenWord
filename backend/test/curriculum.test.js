import assert from 'node:assert/strict';
import { test } from 'node:test';
import { exerciseErrors, lessonErrors } from '../src/course/exerciseValidator.js';
import { buildLesson } from '../src/course/lessonBuilder.js';
import { openCourseLibrary } from '../src/course/library.js';
import { SUPPORTED_LANGUAGES } from '../src/languages.js';
import { CACHE_SCHEMA_VERSION, DIFFICULTIES, LESSONS_PER_CHAPTER, lessonPayload } from '../src/models.js';
import { tryParse } from '../src/schemaTypes.js';
import { trimWordSafe } from '../src/textNormalize.js';
import { englishToGerman, germanLesson, germanToEnglish, makeExercise } from './fixtures.js';

const distinct = (items) => new Set(items).size;

test('every language has every level, and no level repeats a chapter', async () => {
  const library = await openCourseLibrary();
  for (const { code } of SUPPORTED_LANGUAGES) {
    for (const difficulty of DIFFICULTIES) {
      const outline = library.outline(code, difficulty);
      const label = `${code} ${difficulty}`;
      assert.equal(outline.length, Math.min(500, library.size(code)), label);
      assert.equal(distinct(outline.map((it) => it.ladderNumber)), outline.length, label);
      assert.deepEqual([outline[0].chapterNumber, outline.at(-1).chapterNumber], [1, outline.length], label);
      assert.ok(
        outline.every((it) => it.title && it.description),
        label,
      );
    }
  }
  await library.close();
});

test('stored chapters become valid lessons in every language', async () => {
  const library = await openCourseLibrary();
  for (const { code, name } of SUPPORTED_LANGUAGES) {
    const size = library.size(code);
    for (const number of [1, Math.ceil(size / 4), Math.ceil(size / 2), size]) {
      const chapter = await library.chapter(code, number);
      for (let n = 1; n <= LESSONS_PER_CHAPTER; n += 1) {
        const lesson = buildLesson(chapter, { languageCode: code, languageName: name }, n);
        const label = `${code} chapter ${number} lesson ${n}`;
        assert.deepEqual(lessonErrors(lesson, code), [], label);
        assert.ok(lesson.exercises.length >= 8, label);
        assert.equal(distinct(lesson.exercises.map((it) => it.id)), lesson.exercises.length, label);
      }
    }
  }
  await library.close();
});

test('titles are shortened at a word boundary', () => {
  assert.equal(trimWordSafe('  Short   title ', 44), 'Short title');
  assert.equal(trimWordSafe('Ordering coffee, and cake', 18), 'Ordering coffee');
});

const assertRejected = (fields, language, reason) => {
  const errors = exerciseErrors(makeExercise(fields), language);
  assert.ok(
    errors.some((it) => it.includes(reason)),
    `expected "${reason}" in ${JSON.stringify(errors)}`,
  );
};

test('an answer that repeats the prompt is rejected', () => {
  assertRejected(
    {
      type: 'FREE_TYPE_TRANSLATE',
      prompt: 'Wasser',
      promptLanguage: 'de',
      answerLanguage: 'en',
      correctAnswer: 'Wasser',
    },
    'de',
    'Same-Text Collision',
  );
});

test('an Urdu answer in Latin letters is rejected', () => {
  assertRejected(
    {
      type: 'FREE_TYPE_TRANSLATE',
      prompt: 'water',
      promptLanguage: 'en',
      answerLanguage: 'ur',
      direction: 'ENGLISH_TO_TARGET',
      correctAnswer: 'paani',
    },
    'ur',
    'missing ur script',
  );
});

test('a word gloss holding the whole translation is rejected', () => {
  const words = ['Es', 'geht', 'mir', 'gut'];
  assertRejected(
    {
      ...germanToEnglish,
      promptGloss: {
        sentence: 'Es geht mir gut',
        tokens: words.map((word, index) => ({
          index,
          word,
          meaning: index < 2 ? 'I am doing well' : 'well',
        })),
      },
    },
    'de',
    'Anti-Sentence-Dump',
  );
});

test('a word bank must be able to form the answer', () => {
  assertRejected({ ...englishToGerman, wordBank: ['Wie', 'geht'] }, 'de', 'missing required answer token');
});

test('valid exercises are accepted in both directions and without spaces', () => {
  assert.deepEqual(exerciseErrors(makeExercise(germanToEnglish), 'de'), []);
  assert.deepEqual(exerciseErrors(makeExercise(englishToGerman), 'de'), []);
  const japanese = makeExercise({
    type: 'LISTENING_WORD_BANK',
    prompt: 'Listen and arrange the Japanese phrase',
    promptLanguage: 'en',
    answerLanguage: 'ja',
    direction: 'ENGLISH_TO_TARGET',
    ttsText: '水をください',
    wordBank: ['水', 'を', 'ください', '茶'],
    correctAnswer: '水をください',
  });
  assert.deepEqual(exerciseErrors(japanese, 'ja'), []);
  assert.deepEqual(lessonErrors(tryParse(lessonPayload, germanLesson()), 'de'), []);
});

test('AI output is cleaned up to the types the app expects', () => {
  const lesson = tryParse(lessonPayload, {
    guidebook: { summary: 'Guide', rules: null },
    exercises: [{ type: 'MATCH_PAIRS', correctAnswer: 5, isCognate: 'true', options: null, extra: 1 }],
  });
  assert.equal(lesson.schemaVersion, CACHE_SCHEMA_VERSION);
  assert.deepEqual(lesson.guidebook.rules, []);
  const [ex] = lesson.exercises;
  assert.equal(ex.correctAnswer, '5');
  assert.equal(ex.isCognate, true);
  assert.deepEqual(ex.options, []);
  assert.equal(ex.ttsText, null);
  assert.ok(!('extra' in ex));
  assert.equal(tryParse(lessonPayload, { exercises: [] }), null);
});
