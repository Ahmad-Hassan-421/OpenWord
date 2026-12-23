import { flag, integer, list, object, text } from './schemaTypes.js';

/** Bump when the lesson format changes: stored lessons with an older version are generated again. */
export const CACHE_SCHEMA_VERSION = 4;
export const LESSONS_PER_CHAPTER = 15;
export const INITIAL_CHAPTERS = 500;
export const DIFFICULTIES = ['beginner', 'intermediate', 'advanced', 'fluent'];

const guidebook = object({
  summary: text(),
  rules: list(
    object({
      title: text(),
      explanation: text(),
      exampleTarget: text(),
      exampleTransliteration: text(null),
      exampleEnglish: text(),
    }),
  ),
});

const wordGloss = object({
  word: text(),
  transliteration: text(null),
  meaning: text(),
  partOfSpeech: text(null),
  index: integer(0),
  phraseGroupId: text(null),
});

const phraseGroup = object({
  id: text(),
  tokenIndices: list(integer()),
  phraseText: text(),
  combinedMeaning: text(),
  literalNote: text(null),
});

const sentenceGloss = object(
  {
    sentence: text(),
    sentenceLanguage: text(''),
    glossLanguage: text('en'),
    tokens: list(wordGloss),
    phraseGroups: list(phraseGroup),
  },
  null,
);

const exercise = object({
  id: text(''),
  type: text(),
  instruction: text(''),
  prompt: text(''),
  promptLanguage: text(''),
  answerLanguage: text(''),
  direction: text('TARGET_TO_ENGLISH'),
  promptText: text(''),
  promptInstruction: text(''),
  expectedAnswer: text(''),
  isCognate: flag(false),
  promptTransliteration: text(null),
  ttsText: text(null),
  options: list(text()),
  wordBank: list(text()),
  pairs: list(object({ id: text(), left: text(), right: text() })),
  dialogue: list(
    object({
      speaker: text(),
      targetLine: text(),
      transliteration: text(null),
      englishLine: text(),
      promptGloss: sentenceGloss,
    }),
  ),
  correctAnswer: text(''),
  acceptedAnswers: list(text()),
  grammarNote: text(null),
  newWordTarget: text(null),
  newWordTransliteration: text(null),
  newWordMeaning: text(null),
  newWordPartOfSpeech: text(null),
  newWordUsageExample: text(null),
  newWordUsageEnglish: text(null),
  microGrammarTitle: text(null),
  microGrammarBody: text(null),
  microGrammarExample: text(null),
  wordBreakdown: list(wordGloss),
  phraseGroups: list(phraseGroup),
  promptGloss: sentenceGloss,
  passageTitle: text(null),
  passageGenre: text(null),
  passageText: text(null),
  passageTransliteration: text(null),
  passageGloss: sentenceGloss,
  mistakeSentenceTokens: list(object({ tokenIndex: integer(), text: text(), isWrong: flag(false) })),
  questionGuide: object(
    { title: text(), hint: text(), patternExample: text(null), keyRule: text(null) },
    null,
  ),
  taughtWords: list(text()),
});

const lessonPayload = object({
  schemaVersion: integer(CACHE_SCHEMA_VERSION),
  guidebook,
  exercises: list(exercise),
});

const chapterPlan = object({
  chapterNumber: integer(),
  themeTitle: text(),
  description: text(),
  vocabCluster: list(text()),
  lessons: list(
    object({
      lessonNumber: integer(),
      title: text(),
      microTopic: text(),
      archetype: text(),
      targetWords: list(text()),
    }),
  ),
});

/** Ten consecutive chapters that were planned together. */
const unitBlueprint = object({
  blockStartChapter: integer(),
  blockEndChapter: integer(),
  chapters: list(chapterPlan),
});

export { chapterPlan, exercise, guidebook, lessonPayload, unitBlueprint };

/** AI output fills either the old or the new name of these fields. */
export const promptOf = (ex) => ex.promptText.trim() || ex.prompt.trim();
export const instructionOf = (ex) => ex.promptInstruction.trim() || ex.instruction.trim();
export const answerOf = (ex) => ex.expectedAnswer.trim() || ex.correctAnswer.trim();
