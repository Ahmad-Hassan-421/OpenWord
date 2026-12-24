import { answerOf, instructionOf, promptOf } from '../models.js';
import { comparable } from '../textNormalize.js';
import { isBlank } from '../util.js';

const DIRECTIONS = new Set(['TARGET_TO_ENGLISH', 'ENGLISH_TO_TARGET', 'TARGET_MONO']);
const LATIN_TARGETS = new Set(['de', 'es', 'fr', 'it', 'pt']);
const MIN_EXERCISES = 6;

const TYPE_ALIASES = {
  WORD_BANK: 'WORD_BANK_TRANSLATE',
  FREE_TYPING: 'FREE_TYPE_TRANSLATE',
  MULTIPLE_CHOICE: 'MULTIPLE_CHOICE_CONTEXT',
  FILL_IN_BLANK: 'FILL_IN_THE_BLANK',
  LISTENING: 'LISTENING_COMPREHENSION',
  MINI_DIALOGUE: 'DIALOGUE_STORY',
  SPEAKING: 'SPEAKING_PRACTICE',
};

const DEFAULT_INSTRUCTIONS = {
  NEW_WORD_INTRO: 'Meet this new word',
  MICRO_GRAMMAR_TIP: 'Quick grammar insight',
  MATCH_PAIRS: 'Tap the matching pairs',
  WORD_BANK_TRANSLATE: 'Translate into English',
  FREE_TYPE_TRANSLATE: 'Type the English meaning',
  MULTIPLE_CHOICE_CONTEXT: 'Choose the best answer',
  LISTENING_WORD_BANK: 'Tap the words you hear',
  LISTENING_TYPE: 'Type what you hear',
  LISTENING_COMPREHENSION: 'Listen and choose the best answer',
  READING_PASSAGE: 'Read the passage and answer',
  DIALOGUE_STORY: 'Follow the conversation and answer',
  SPEAKING_PRACTICE: 'Speak this phrase aloud',
  SPOT_THE_MISTAKE: 'Tap the wrong word and pick the fix',
  FILL_IN_THE_BLANK: 'Complete the sentence',
};

const TO_TARGET_INSTRUCTIONS = {
  WORD_BANK_TRANSLATE: 'Translate into the target language',
  FREE_TYPE_TRANSLATE: 'Type the translation',
};

const FIXED_ANSWERS = { NEW_WORD_INTRO: 'continue', MICRO_GRAMMAR_TIP: 'continue', MATCH_PAIRS: 'matched' };

const TARGET_SCRIPTS = {
  ja: /[\u3040-\u30FF\u4E00-\u9FFF]/,
  ko: /[\uAC00-\uD7AF\u1100-\u11FF]/,
  zh: /[\u4E00-\u9FFF]/,
  ur: /[\u0600-\u06FF\u0750-\u077F\uFB50-\uFDFF\uFE70-\uFEFF]/,
};

const isTranslation = (type) => type === 'WORD_BANK_TRANSLATE' || type === 'FREE_TYPE_TRANSLATE';
const isTeaching = (type) => type in FIXED_ANSWERS;

export function canonicalType(rawType) {
  const type = rawType.trim().toUpperCase();
  return TYPE_ALIASES[type] ?? type;
}

function resolveType(ex) {
  if (ex.type.trim().toUpperCase() !== 'LISTENING') return canonicalType(ex.type);
  if (ex.wordBank.length > 0) return 'LISTENING_WORD_BANK';
  return ex.options.length > 0 ? 'LISTENING_COMPREHENSION' : 'LISTENING_TYPE';
}

function fallbackPrompt(ex, type) {
  switch (type) {
    case 'NEW_WORD_INTRO':
      return ex.newWordTarget?.trim() ?? '';
    case 'MICRO_GRAMMAR_TIP':
      return ex.microGrammarTitle?.trim() || ex.microGrammarExample?.trim() || '';
    case 'MATCH_PAIRS':
      return 'Tap matching pairs';
    case 'LISTENING_WORD_BANK':
    case 'LISTENING_TYPE':
    case 'LISTENING_COMPREHENSION':
      return 'Listen carefully';
    case 'READING_PASSAGE': {
      const title = ex.passageTitle?.trim();
      return title ? `Read "${title}" and choose the right answer` : 'Read the passage and answer';
    }
    case 'DIALOGUE_STORY':
      return 'Read the conversation and choose the right answer';
    default:
      return '';
  }
}

function resolveDirection(ex, type, targetLanguage) {
  const direction = ex.direction.trim().toUpperCase();
  if (DIRECTIONS.has(direction)) return direction;
  if (targetLanguage === 'en') return 'TARGET_MONO';
  const from = ex.promptLanguage.trim().toLowerCase();
  const to = ex.answerLanguage.trim().toLowerCase();
  if (from === 'en' && to === targetLanguage) return 'ENGLISH_TO_TARGET';
  if (from === targetLanguage && to === 'en') return 'TARGET_TO_ENGLISH';
  return isTranslation(type) ? 'ENGLISH_TO_TARGET' : 'TARGET_TO_ENGLISH';
}

/** Fills in what the AI left out and mirrors the old and new field names, which the app reads both. */
export function normalizeExercise(ex, targetLanguage) {
  const type = resolveType(ex);
  const rawPrompt = promptOf(ex);
  const prompt = rawPrompt || fallbackPrompt(ex, type);
  const direction = resolveDirection(ex, type, targetLanguage);
  const instruction =
    instructionOf(ex) ||
    (direction === 'ENGLISH_TO_TARGET' && TO_TARGET_INSTRUCTIONS[type]) ||
    DEFAULT_INSTRUCTIONS[type] ||
    'Choose the best answer';
  const answer = answerOf(ex) || FIXED_ANSWERS[type] || '';

  const languageUnless = (englishDirection) => (direction === englishDirection ? 'en' : targetLanguage);
  const promptLanguage = ex.promptLanguage.trim().toLowerCase() || languageUnless('ENGLISH_TO_TARGET');
  const answerLanguage = ex.answerLanguage.trim().toLowerCase() || languageUnless('TARGET_TO_ENGLISH');

  const rawTokens = ex.promptGloss?.tokens.length > 0 ? ex.promptGloss.tokens : ex.wordBreakdown;
  const tokens = rawTokens.map((token, index) => (token.index === 0 ? { ...token, index } : token));
  const phraseGroups =
    ex.promptGloss?.phraseGroups.length > 0 ? ex.promptGloss.phraseGroups : ex.phraseGroups;
  const promptGloss =
    ex.promptGloss || tokens.length > 0
      ? {
          sentence: ex.promptGloss?.sentence.trim() ? ex.promptGloss.sentence : prompt,
          sentenceLanguage: ex.promptGloss?.sentenceLanguage.trim() || promptLanguage,
          glossLanguage:
            ex.promptGloss?.glossLanguage.trim() || (promptLanguage === 'en' ? targetLanguage : 'en'),
          tokens,
          phraseGroups,
        }
      : null;

  const isReading = type === 'READING_PASSAGE';
  return {
    ...ex,
    type,
    instruction,
    promptInstruction: instruction,
    prompt,
    promptText: prompt,
    correctAnswer: answer,
    expectedAnswer: answer,
    direction,
    promptLanguage,
    answerLanguage,
    passageText: ex.passageText?.trim() || (isReading && rawPrompt ? rawPrompt : (ex.passageText ?? null)),
    passageGloss: ex.passageGloss ?? (isReading ? promptGloss : null),
    wordBreakdown: tokens,
    phraseGroups,
    promptGloss,
    acceptedAnswers: [...new Set([...ex.acceptedAnswers, answer].map((it) => it.trim()).filter(Boolean))],
  };
}

const sameText = (a, b) => comparable(a) === comparable(b);

function translationErrors(ex, language) {
  const errors = [];
  const { type, direction, promptLanguage, answerLanguage } = ex;
  const prompt = promptOf(ex);
  const answer = answerOf(ex);
  const isChoice = type === 'MULTIPLE_CHOICE_CONTEXT';
  const isTranslationTask =
    isTranslation(type) || type === 'LISTENING_TYPE' || type === 'LISTENING_WORD_BANK' || isChoice;
  const collides = sameText(answer, prompt);

  if (isTranslationTask && direction !== 'TARGET_MONO' && !ex.isCognate && collides) {
    errors.push(
      `failed Same-Text Collision check: promptText ('${prompt}') equals expectedAnswer ('${answer}') for direction ${direction}.`,
    );
  }
  if (language === 'en') {
    if (isTranslationTask && collides) {
      errors.push('for English course cannot ask for exact same English text as answer.');
    }
    return errors;
  }

  if (isTranslation(type) || (isChoice && direction !== 'TARGET_MONO')) {
    if (promptLanguage === answerLanguage) {
      errors.push(
        `promptLanguage ('${promptLanguage}') cannot equal answerLanguage ('${answerLanguage}') for translation.`,
      );
    }
    if (direction === 'TARGET_TO_ENGLISH' && answerLanguage !== 'en') {
      errors.push(`with direction TARGET_TO_ENGLISH must set answerLanguage='en' (was '${answerLanguage}').`);
    }
    if (direction === 'ENGLISH_TO_TARGET' && answerLanguage !== language) {
      errors.push(
        `with direction ENGLISH_TO_TARGET must set answerLanguage='${language}' (was '${answerLanguage}').`,
      );
    }
  }
  if (isChoice && direction === 'TARGET_MONO' && collides) {
    errors.push(`contextual multiple-choice promptText cannot equal expectedAnswer ('${answer}').`);
  }
  if (
    LATIN_TARGETS.has(language) &&
    isTranslation(type) &&
    direction === 'ENGLISH_TO_TARGET' &&
    promptLanguage !== 'en'
  ) {
    errors.push("direction ENGLISH_TO_TARGET must have promptLanguage='en'.");
  }
  return errors;
}

function scriptErrors(ex, language) {
  const script = TARGET_SCRIPTS[language];
  if (!script || isTeaching(ex.type)) return [];
  /** Abbreviations such as "UFO" are written in Latin letters everywhere. */
  const isTarget = (text) => script.test(text) || /^[A-Z]{2,5}$/.test(text);
  const errors = [];
  const prompt = promptOf(ex);
  const answer = answerOf(ex);

  if (answer && ex.answerLanguage === language && !isTarget(answer)) {
    errors.push(
      `expects answerLanguage='${language}' but expectedAnswer '${answer}' is missing ${language} script characters.`,
    );
  }
  if (
    answer &&
    ex.answerLanguage === 'en' &&
    ex.type !== 'SPEAKING_PRACTICE' &&
    (!/[a-zA-Z]/.test(answer) || script.test(answer))
  ) {
    errors.push(
      `expects English answerLanguage='en' but expectedAnswer '${answer}' contains non-English script or lacks English words.`,
    );
  }
  if (
    ex.promptLanguage === language &&
    (isTranslation(ex.type) || ex.type === 'MULTIPLE_CHOICE_CONTEXT') &&
    !isTarget(prompt)
  ) {
    errors.push(`has promptLanguage='${language}' but prompt '${prompt}' is missing ${language} script.`);
  }
  return errors;
}

const tile = (raw) =>
  raw
    .trim()
    .normalize('NFKC')
    .toLowerCase()
    .replace(/^[\s¿¡"“”«»„'‘’(「『《…–—-]+|[\s.,!?;:"“”«»)。、，．；！？：؟۔،؛」』》…–—-]+$/gu, '')
    .trim();

/** Whether some of the tiles, each used once, can be put together to exactly this text. */
const canAssemble = (text, pool) =>
  text === '' ||
  pool.some((it, i) => it && text.startsWith(it) && canAssemble(text.slice(it.length), pool.toSpliced(i, 1)));

function wordBankErrors(ex) {
  if (ex.wordBank.length === 0) return [`(${ex.type}) requires non-empty wordBank tiles.`];
  const answer = answerOf(ex);
  const tiles = ex.wordBank.map(tile).filter(Boolean);

  if ((ex.answerLanguage === 'ja' || ex.answerLanguage === 'zh') && !answer.includes(' ')) {
    const pool = tiles.map((it) => it.replaceAll(' ', ''));
    return canAssemble(tile(answer).replaceAll(' ', ''), pool)
      ? []
      : [`wordBank cannot assemble '${answer}' from its tiles.`];
  }

  return answer
    .split(/\s+/)
    .map(tile)
    .filter(Boolean)
    .flatMap((token) => {
      const index = tiles.indexOf(token);
      if (index === -1)
        return [`wordBank is missing required answer token '${token}' to assemble '${answer}'.`];
      tiles.splice(index, 1);
      return [];
    });
}

function structureErrors(ex) {
  const { type, options } = ex;
  const hasAnswerOption = options.some((it) => sameText(it, answerOf(ex)));
  const errors = [];
  const require = (condition, message) => {
    if (!condition) errors.push(message);
  };

  switch (type) {
    case 'WORD_BANK_TRANSLATE':
      return wordBankErrors(ex);
    case 'LISTENING_WORD_BANK':
      errors.push(...wordBankErrors(ex));
      require(!isBlank(ex.ttsText), '(LISTENING_WORD_BANK) requires non-blank ttsText.');
      break;
    case 'LISTENING_TYPE':
    case 'LISTENING_COMPREHENSION':
      require(!isBlank(ex.ttsText), `(${type}) requires non-blank ttsText for audio playback.`);
      require(type === 'LISTENING_TYPE' || options.length >= 3, `(${type}) requires at least 3 options.`);
      break;
    case 'MULTIPLE_CHOICE_CONTEXT':
      require(options.length >= 3, `(${type}) requires at least 3 options.`);
      require(options.length < 3 ||
        hasAnswerOption, `options must contain expectedAnswer '${answerOf(ex)}'.`);
      break;
    case 'FILL_IN_THE_BLANK':
      require(options.length === 0 ||
        hasAnswerOption, `FILL_IN_THE_BLANK options must contain expectedAnswer '${answerOf(ex)}'.`);
      break;
    case 'MATCH_PAIRS':
      require(ex.pairs.length >= 3, '(MATCH_PAIRS) requires at least 3 pairs.');
      break;
    case 'READING_PASSAGE':
      require((ex.passageText?.trim() ?? '').length >= 6, `(${type}) requires a meaningful passageText.`);
      require(options.length >= 3, `(${type}) requires at least 3 comprehension options.`);
      break;
    case 'DIALOGUE_STORY':
      require(ex.dialogue.length >= 2, `(${type}) requires at least 2 dialogue turns.`);
      break;
    case 'SPOT_THE_MISTAKE': {
      const wrongTokens = ex.mistakeSentenceTokens.filter((it) => it.isWrong);
      require(ex.mistakeSentenceTokens.length >= 3 &&
        wrongTokens.length === 1, `(${type}) requires mistakeSentenceTokens with exactly 1 wrong token.`);
      require(options.length >= 2, `(${type}) requires replacement options.`);
      break;
    }
    default:
  }
  return errors;
}

const wordCount = (normalized) => normalized.split(' ').filter(Boolean).length;

function glossErrors(ex) {
  if (!ex.promptGloss || ex.promptGloss.tokens.length === 0) return [];
  const { tokens, phraseGroups } = ex.promptGloss;
  const errors = [];

  const sentence = comparable(answerOf(ex));
  if (tokens.length >= 4 && wordCount(sentence) >= 4) {
    for (const { word, meaning } of tokens) {
      if (wordCount(comparable(word)) <= 1 && comparable(meaning) === sentence) {
        errors.push(
          `failed Anti-Sentence-Dump check: token '${word}' has meaning '${meaning}' identical to full sentence translation.`,
        );
      }
    }
  }

  const groupIds = new Set(phraseGroups.map((it) => it.id));
  for (const { id, combinedMeaning, tokenIndices } of phraseGroups) {
    if (isBlank(combinedMeaning)) errors.push(`phraseGroup '${id}' is missing combinedMeaning.`);
    if (tokenIndices.some((it) => it < 0 || it >= tokens.length)) {
      errors.push(
        `phraseGroup '${id}' has out-of-bounds tokenIndices [${tokenIndices.join(', ')}] for ${tokens.length} tokens.`,
      );
    }
  }
  for (const { word, phraseGroupId } of tokens) {
    if (!isBlank(phraseGroupId) && !groupIds.has(phraseGroupId)) {
      errors.push(`token '${word}' references unknown phraseGroupId '${phraseGroupId}'.`);
    }
  }
  return errors;
}

/** Returns what is wrong with an exercise; an empty list means it can be shown to a learner. */
export function exerciseErrors(rawExercise, language, position = 1) {
  const ex = normalizeExercise(rawExercise, language);
  const label = `Exercise #${position} (${ex.id}, type=${ex.type})`;
  if (!(ex.type in DEFAULT_INSTRUCTIONS)) return [`${label} has unsupported type '${ex.type}'.`];
  return [
    ...(promptOf(ex) ? [] : ['is missing prompt/promptText.']),
    ...(answerOf(ex) ? [] : ['is missing correctAnswer/expectedAnswer.']),
    ...translationErrors(ex, language),
    ...scriptErrors(ex, language),
    ...structureErrors(ex),
    ...glossErrors(ex),
  ].map((error) => `${label} ${error}`);
}

export function lessonErrors({ exercises }, language) {
  if (exercises.length < MIN_EXERCISES) {
    return [`Lesson must contain at least ${MIN_EXERCISES} exercises (found ${exercises.length}).`];
  }
  return exercises.flatMap((ex, index) => exerciseErrors(ex, language, index + 1));
}
