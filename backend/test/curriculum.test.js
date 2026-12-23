import assert from 'node:assert/strict';
import { test } from 'node:test';
import { cefrForChapter, planChapters } from '../src/curriculum/chapters.js';
import { exerciseErrors, lessonErrors } from '../src/curriculum/exerciseValidator.js';
import { MAX_SIBLING_OVERLAP, comparablePrompts, overlapRatio } from '../src/curriculum/lessonQuality.js';
import { defaultUnitBlueprint } from '../src/curriculum/store.js';
import { CACHE_SCHEMA_VERSION, lessonPayload } from '../src/models.js';
import { tryParse } from '../src/schemaTypes.js';
import { comparable, trimWordSafe } from '../src/textNormalize.js';
import { englishToGerman, germanLesson, germanToEnglish, makeExercise } from './fixtures.js';

const distinct = (items) => new Set(items).size;

test('every sixth level is a grammar level', () => {
  const levels = [
    ...planChapters('Spanish', 'beginner', 1, 500),
    ...planChapters('Spanish', 'beginner', 501, 600),
  ];
  assert.equal(levels.length, 600);
  for (const { chapterNumber, chapterType } of levels) {
    assert.equal(chapterType, chapterNumber % 6 === 0 ? 'grammar' : 'standard', `level ${chapterNumber}`);
  }
});

test('CEFR levels ramp up with the chapter number', () => {
  const expected = {
    beginner: [
      [1, 'Pre-A1'],
      [30, 'Pre-A1'],
      [31, 'A1'],
      [100, 'A1'],
      [101, 'A2'],
      [200, 'A2'],
      [201, 'B1'],
      [320, 'B1'],
      [321, 'B2'],
      [430, 'B2'],
      [431, 'C1'],
      [500, 'C1'],
    ],
    intermediate: [
      [1, 'B1'],
      [500, 'C2'],
    ],
    advanced: [
      [1, 'C1'],
      [450, 'C2+'],
    ],
    fluent: [
      [1, 'C2'],
      [351, 'C2+'],
    ],
  };
  for (const [difficulty, steps] of Object.entries(expected)) {
    for (const [chapter, level] of steps) {
      assert.equal(cefrForChapter(difficulty, chapter), level, `${difficulty} ${chapter}`);
    }
  }
});

test('the built-in unit plan gives each chapter 15 different lessons', () => {
  const { chapters } = defaultUnitBlueprint({ languageName: 'German', difficultyTier: 'beginner' }, 1, 10);
  assert.equal(chapters.length, 10);
  const [first, second] = chapters.map((it) => it.lessons);
  for (const lessons of [first, second]) {
    assert.equal(lessons.length, 15);
    assert.equal(distinct(lessons.map((it) => it.title)), 15);
  }
  assert.equal(distinct([...first, ...second].map((it) => it.title)), 30);
  assert.equal(distinct(first.map((it) => it.microTopic)), 15);
  const archetypes = first.map((it) => it.archetype);
  assert.ok(!archetypes.includes('MIXED_PRACTICE'));
  for (const archetype of ['LISTENING_LAB', 'READING_CORNER', 'DIALOGUE_STORY']) {
    assert.ok(archetypes.includes(archetype), archetype);
  }
});

test('repeated prompts count as overlap', () => {
  const siblings = new Set(['Guten Morgen!', 'Ich trinke Wasser.'].map(comparable));
  const exercises = [
    makeExercise({ type: 'MULTIPLE_CHOICE_CONTEXT', prompt: 'Guten Morgen!' }),
    makeExercise({ type: 'WORD_BANK_TRANSLATE', prompt: 'Ich trinke Wasser.' }),
  ];
  assert.ok(overlapRatio(comparablePrompts(exercises), siblings) > MAX_SIBLING_OVERLAP);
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
