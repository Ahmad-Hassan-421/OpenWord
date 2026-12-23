import { answerOf, promptOf } from '../models.js';
import { comparable } from '../textNormalize.js';
import { isBlank } from '../util.js';
import { canonicalType } from './exerciseValidator.js';

/** Share of a lesson's prompts that may repeat what neighbouring lessons already asked. */
export const MAX_SIBLING_OVERLAP = 0.1;

const LISTENING_TYPES = new Set(['LISTENING_WORD_BANK', 'LISTENING_TYPE', 'LISTENING_COMPREHENSION']);
const NON_PRACTICE_TYPES = new Set(['NEW_WORD_INTRO', 'MICRO_GRAMMAR_TIP', 'MATCH_PAIRS']);
const PLACEHOLDER_PROMPTS = new Set(['tap pairs to connect', 'tap play or snail (0.55x) to listen']);

function contentOf(ex) {
  const type = canonicalType(ex.type);
  if (LISTENING_TYPES.has(type) && !isBlank(ex.ttsText)) return ex.ttsText;
  if (type === 'READING_PASSAGE' && !isBlank(ex.passageText)) return ex.passageText;
  return promptOf(ex);
}

/** Normalised sentences of a lesson, used to notice repeats between lessons. */
export const comparablePrompts = (exercises) =>
  exercises
    .filter(
      (ex) =>
        canonicalType(ex.type) !== 'MATCH_PAIRS' && !PLACEHOLDER_PROMPTS.has(promptOf(ex).toLowerCase()),
    )
    .map((ex) => comparable(contentOf(ex)))
    .filter(Boolean);

export const overlapRatio = (prompts, siblingPrompts) =>
  prompts.length === 0 ? 0 : prompts.filter((it) => siblingPrompts.has(it)).length / prompts.length;

export function countRepeatedPrompts(exercises) {
  const keys = exercises
    .filter((ex) => !NON_PRACTICE_TYPES.has(canonicalType(ex.type)))
    .map((ex) => [canonicalType(ex.type), ex.direction, comparable(promptOf(ex))])
    .filter(([, , prompt]) => prompt)
    .map((key) => key.join('|'));
  return keys.length - new Set(keys).size;
}

/** Fills in a missing hint and removes the answer from one that gives it away. */
export function spoilerFreeGuide(ex, index, languageName) {
  const guide = ex.questionGuide ?? {
    title: `Clue #${index + 1}`,
    hint: `Check word order, verb ending, and how the key vocabulary fits this ${languageName} context.`,
    patternExample: null,
    keyRule: 'Match meaning and sentence role step-by-step.',
  };
  const answer = comparable(answerOf(ex));
  if (answer.length < 3 || answer === 'matched' || answer === 'continue') return guide;

  const revealsAnswer = (text) => comparable(text ?? '').includes(answer);
  return {
    ...guide,
    title: revealsAnswer(guide.title) ? 'Grammar & Meaning Tip' : guide.title,
    hint: revealsAnswer(guide.hint)
      ? 'Focus on the word order and core vocabulary pattern introduced in this lesson—avoid literal word-by-word guessing.'
      : guide.hint,
    patternExample: revealsAnswer(guide.patternExample) ? null : guide.patternExample,
  };
}
