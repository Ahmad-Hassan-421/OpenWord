import { isGrammarChapter } from './chapters.js';

const LESSONS_PER_SECTION = 5;

/** First words of the chapter title, short enough to build lesson titles from. */
function shortThemeTag(chapterTitle) {
  const cleaned = chapterTitle
    .replace(/^Grammar Mastery:/, '')
    .replace(/\(Unit \d+\)/g, '')
    .replace(/• Part \d+/g, '')
    .trim();
  const [firstClause] = cleaned.split(/[&,•:]/);
  return firstClause.trim().split(' ').filter(Boolean).slice(0, 2).join(' ') || 'Core Topic';
}

const CHAPTER_1_TITLES = [
  'Hello & Goodbye',
  'Please & Thank You',
  'Greeting Word Order',
  'Audio Greeting Check',
  'Greetings Sprint',
  'Reading a Welcome Note',
  'Slow Audio Hellos',
  'Casual & Formal Hello',
  'Note & Voice Mix',
  'Both-Way Greetings',
  'First Cafe Hello',
  'Pronouncing Hellos',
  'Polite Address Cues',
  'Morning Greet Story',
  'Level 1 Checkpoint',
];

const CHAPTER_2_TITLES = [
  'Names & Origins',
  'My Name Is...',
  "Verb 'To Be' Intro",
  'Hearing Country Names',
  'Introductions Sprint',
  'Reading a Name Badge',
  'Slow Intro Phrases',
  'Meeting Someone New',
  'Badge & Audio Mix',
  'Both-Way Introductions',
  'Front Desk Check-In',
  'Speaking Your Origin',
  'Pronoun Order Tip',
  'New Neighbor Story',
  'Level 2 Checkpoint',
];

const themedTitles = (tag, chapterNumber) => [
  `${tag} Essentials`,
  `Building ${tag} Phrases`,
  `${tag} Pattern Tip`,
  `${tag} Audio Lab`,
  `${tag} Section Review`,
  `Reading ${tag} Notes`,
  `Slow ${tag} Listening`,
  `${tag} Small Talk`,
  `Read & Hear ${tag}`,
  `Both-Way ${tag}`,
  `Real-Life ${tag}`,
  `Speaking ${tag} Aloud`,
  `${tag} Structure Check`,
  `${tag} Mini-Story`,
  `Level ${chapterNumber} Checkpoint`,
];

const grammarSlots = (tag, chapterNumber, cefrLevel) => [
  [
    `${tag} Rules`,
    `Introducing ${tag} rule foundations (${cefrLevel})`,
    'GRAMMAR_RULE_INTRO',
    `Core pattern breakdown for ${tag}`,
  ],
  [
    `${tag} Forms`,
    'Recognizing endings, particles & word order',
    'CONJUGATION_DRILL',
    'Guided form recognition drills',
  ],
  [
    'Clause Building',
    `Step-by-step clause construction for ${tag}`,
    'CLOZE_BUILDER',
    'Sentence slot assembly & agreement',
  ],
  [
    'Grammar by Ear',
    `Hearing ${tag} markers in spoken audio`,
    'LISTENING_GRAMMAR',
    'Audio recognition of grammatical cues',
  ],
  [
    'Rule Sprint I',
    'Fast recall across Section 1 grammar patterns',
    'SECTION_REVIEW',
    'Quick check on core mechanics',
  ],
  [
    `Expanded ${tag}`,
    'Negation, questions & modifier placement',
    'EXPANDED_RULES',
    'Secondary structure rules & contrasts',
  ],
  [
    'Reading Grammar Note',
    `Short realistic note highlighting ${tag}`,
    'READING_GRAMMAR',
    'Contextual passage & rule check',
  ],
  [
    'Syntax Transforms',
    'Transforming statements & cloze accuracy',
    'SYNTAX_TRANSFORMS',
    'Precision inflection & rewrite drills',
  ],
  [
    'Spoken Syntax Lab',
    'Slow 0.55x dictation & grammar listening',
    'SPOKEN_SYNTAX_LAB',
    'Spoken syntax comprehension',
  ],
  [
    'Live Grammar Chat',
    `Applying ${tag} naturally in dialogue`,
    'CONVERSATION_PRACTICE',
    "Situational replies using today's grammar",
  ],
  [
    'Spot the Mistake',
    `Detecting & fixing subtle errors in ${tag}`,
    'SPOT_THE_MISTAKE',
    'Error spotting & correction',
  ],
  [
    'Applied Reading',
    'Multi-sentence reading with combined forms',
    'APPLIED_READING',
    'Connected reading comprehension',
  ],
  [
    'Both-Way Grammar',
    `Bidirectional production of ${tag} patterns`,
    'BIDIRECTIONAL_DRILL',
    'Target <-> English syntax mastery',
  ],
  [
    'Grammar Story',
    `4-turn interactive story showcasing ${tag}`,
    'DIALOGUE_STORY',
    'Conversational story comprehension',
  ],
  [
    `Level ${chapterNumber} Checkpoint`,
    `Final synthesis of ${tag} mastery`,
    'CHAPTER_CHECKPOINT',
    `Comprehensive checkpoint for Level ${chapterNumber}`,
  ],
];

const standardSlots = (tag, cefrLevel) => [
  [
    `Core words & sounds for ${tag} (${cefrLevel})`,
    'VOCAB_INTRO',
    'Introduce foundational words & pronunciation',
  ],
  [`Combining new ${tag} words into simple phrases`, 'WORD_BUILDER', 'Word bank & phrase assembly'],
  [`Essential pattern rule for ${tag}`, 'MICRO_GRAMMAR', 'Micro-grammar tip & guided examples'],
  [
    `Audio recognition for ${tag} with Normal & 0.55x`,
    'LISTENING_LAB',
    'Ear training & listening comprehension',
  ],
  ['Section 1 synthesis across Lessons 1–4', 'SECTION_REVIEW', 'Rapid recall & pair matching'],
  [
    `Short reading passage on ${tag} with tap glosses`,
    'READING_CORNER',
    'Interactive reading & comprehension',
  ],
  [`Spoken ${tag} sentences & slow 0.55x dictation`, 'LISTENING_DRILL', 'Audio dictation & listening tray'],
  [
    `Everyday polite exchanges around ${tag}`,
    'CONVERSATION_PRACTICE',
    'Natural replies & situational prompts',
  ],
  [
    'Combined reading snippet & spoken audio check',
    'READING_LISTENING_MIX',
    'Cross-modal reading & listening',
  ],
  [
    `Switching Target <-> English cleanly for ${tag}`,
    'BIDIRECTIONAL_DRILL',
    'Bidirectional translation drills',
  ],
  [`Practical real-life scenario using ${tag}`, 'SCENARIO_PRACTICE', 'Applied real-world communication'],
  [`Pronunciation & speaking check for ${tag}`, 'SPEAKING_STUDIO', 'Speaking practice & fluency'],
  [`Applied structure & spotting ${tag} mistakes`, 'GRAMMAR_IN_CONTEXT', 'Contextual cloze & error fixing'],
  [
    `4-turn interactive conversation story on ${tag}`,
    'DIALOGUE_STORY',
    'Animated dialogue story & comprehension',
  ],
  ['Final synthesis of vocabulary, audio & syntax', 'CHAPTER_CHECKPOINT', 'End-of-level boss checkpoint'],
];

const toSlot = ([title, microTopic, archetype, focusArea], index) => ({
  lessonNumber: index + 1,
  sectionNumber: Math.floor(index / LESSONS_PER_SECTION) + 1,
  title,
  microTopic,
  archetype,
  focusArea,
});

/** The 15 lessons of a chapter, each with its own archetype so no two feel alike. */
export function defaultLessonSlots(chapterNumber, chapterTitle, chapterType, cefrLevel) {
  const tag = shortThemeTag(chapterTitle);
  if (chapterType === 'grammar' || isGrammarChapter(chapterNumber)) {
    return grammarSlots(tag, chapterNumber, cefrLevel).map(toSlot);
  }
  const openingTitles = { 1: CHAPTER_1_TITLES, 2: CHAPTER_2_TITLES };
  const titles = openingTitles[chapterNumber] ?? themedTitles(tag, chapterNumber);
  return standardSlots(tag, cefrLevel).map((slot, index) => toSlot([titles[index], ...slot], index));
}
