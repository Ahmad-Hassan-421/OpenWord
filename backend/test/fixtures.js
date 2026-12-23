import { exercise } from '../src/models.js';

export const makeExercise = (fields) => exercise({ instruction: 'Test', ...fields }, '');

const gloss = (sentence, sentenceLanguage, words, phraseGroups = []) => ({
  sentence,
  sentenceLanguage,
  glossLanguage: sentenceLanguage === 'en' ? 'de' : 'en',
  tokens: words.map(([word, meaning, phraseGroupId = null], index) => ({
    index,
    word,
    meaning,
    phraseGroupId,
  })),
  phraseGroups,
});

export const germanToEnglish = {
  id: 'de1',
  type: 'WORD_BANK_TRANSLATE',
  prompt: 'Es geht mir gut',
  promptLanguage: 'de',
  answerLanguage: 'en',
  direction: 'TARGET_TO_ENGLISH',
  wordBank: ['I', 'am', 'doing', 'well', 'thanks'],
  correctAnswer: 'I am doing well',
  promptGloss: gloss(
    'Es geht mir gut',
    'de',
    [
      ['Es', 'it', 'p1'],
      ['geht', 'goes', 'p1'],
      ['mir', 'to me', 'p1'],
      ['gut', 'good', 'p1'],
    ],
    [
      {
        id: 'p1',
        tokenIndices: [0, 1, 2, 3],
        phraseText: 'Es geht mir gut',
        combinedMeaning: 'I am doing well',
      },
    ],
  ),
};

export const englishToGerman = {
  id: 'de2',
  type: 'WORD_BANK_TRANSLATE',
  prompt: 'How are you today',
  promptLanguage: 'en',
  answerLanguage: 'de',
  direction: 'ENGLISH_TO_TARGET',
  wordBank: ['Wie', 'geht', 'es', 'dir', 'heute', 'danke'],
  correctAnswer: 'Wie geht es dir heute',
};

/** A valid German lesson. `topic` makes its prompts differ from those of other lessons. */
export const germanLesson = (topic = '') => {
  const suffix = topic && ` ${topic}`;
  return {
    guidebook: { summary: `Guide${suffix}`, rules: [] },
    exercises: [
      { ...germanToEnglish, prompt: `Es geht mir gut${suffix}` },
      { ...englishToGerman, prompt: `How are you today${suffix}` },
      {
        type: 'NEW_WORD_INTRO',
        prompt: `Brot${suffix}`,
        newWordTarget: 'Brot',
        newWordMeaning: 'bread',
        taughtWords: ['Brot', 'Käse'],
      },
      {
        type: 'MICRO_GRAMMAR_TIP',
        prompt: `V2 rule${suffix}`,
        microGrammarTitle: 'Verb Second',
        microGrammarBody: 'Verb goes 2nd.',
      },
      {
        type: 'MULTIPLE_CHOICE_CONTEXT',
        prompt: `Guten Abend${suffix}`,
        promptLanguage: 'de',
        answerLanguage: 'en',
        direction: 'TARGET_TO_ENGLISH',
        options: ['Good evening', 'Good morning', 'Goodbye', 'Please'],
        correctAnswer: 'Good evening',
        questionGuide: { title: 'Good evening tip', hint: 'It means good evening!' },
      },
      {
        type: 'SPEAKING_PRACTICE',
        prompt: `Danke schön${suffix}`,
        ttsText: 'Danke schön',
        correctAnswer: 'Danke schön',
      },
    ],
  };
};
