const STANDARD_THEMES = {
  beginner: [
    'First Greetings & Polite Hellos',
    'Names, Introductions & Countries',
    'Numbers 1–20 & Counting',
    'Essential Drinks & Cafe Basics',
    'Everyday Foods & Ordering',
    'Family Members & Home Ties',
    'Days of the Week & Daily Time',
    'Simple Questions & Yes/No Replies',
    'Colors, Sizes & Describing Things',
    'Neighborhood Places & Streets',
    'Getting Around & Public Transit',
    "Weather & Today's Forecast",
    'Morning Routines & Habits',
    'Rooms & Common Home Objects',
    'Hobbies, Music & Free Time',
    'Shopping, Prices & Paying',
    'Clothing & Everyday Style',
    'Work, School & Daily Roles',
    'Expressing Likes & Favorites',
    'Making Plans for Tonight',
    'Restaurant Table & Polite Requests',
    'Body Parts & Feeling Well',
    'Pharmacy & Simple Needs',
    'Animals, Nature & Outdoors',
    'Phone Calls & Quick Messages',
    'Hotel Check-In & Room Needs',
    'Airport & Train Departures',
    'Talking About Yesterday',
    'Weekend Plans & Future Intent',
    'Polite Etiquette & Warm Goodbyes',
  ],
  intermediate: [
    'Fluent Small Talk & Follow-Up Questions',
    'Expressing Opinions & Nuanced Agreement',
    'Workplace Collaboration & Scheduling',
    'Telling Vivid Stories & Anecdotes',
    'News, Media & Current Conversations',
    'Negotiating, Comparing & Persuading',
    'Cultural Idioms & Everyday Metaphors',
    'Travel Problem-Solving & Emergencies',
    'Social Invitations & Politeness Registers',
    'Technology, Remote Work & Digital Life',
    'Health, Fitness & Lifestyle Habits',
    'Cinema, Books & Critical Reviews',
    'City Living, Housing & Neighbors',
    'Finance, Banking & Everyday Decisions',
    'Career Goals & Project Updates',
  ],
  advanced: [
    'Executive Briefings & Formal Rhetoric',
    'Subtle Irony, Humor & Tone Shifts',
    'Academic Debate & Counterarguments',
    'Legal, Civic & Policy Vocabulary',
    'Literature, Essays & Stylistic Precision',
    'Native-Speed Idiomatic Listening',
    'Cross-Cultural Pragmatics & Diplomacy',
    'Scientific & Technical Explanations',
    'Journalism, Editorials & Media Analysis',
    'Spontaneous Storytelling Under Pressure',
  ],
  fluent: [
    'Regional Dialects & Colloquial Nuance',
    'Literary Subtext & Poetic Cadence',
    'High-Stakes Negotiation & Executive Eloquence',
    'Philosophical & Ethical Discourse',
    'Satire, Wit & Cultural References',
    'Precision Editing & Register Mastery',
    'Live Debate & Rhetorical Devices',
    'Historical Idioms & Classical Expressions',
  ],
};

const GRAMMAR_TOPICS = [
  'Core Word Order & Sentence Architecture',
  'Present Tense Patterns & Agreement',
  'Pronouns, Particles & Case Foundations',
  'Negation, Questions & Modifiers',
  'Past Aspect, Imperfect & Perfect Contrast',
  'Future Tense, Intent & Modality',
  'Prepositions, Connectors & Subordinate Clauses',
  'Conditional Mood & Hypotheticals',
  'Passive Voice & Causative Structures',
  'Honorifics, Politeness & Register Grammar',
  'Relative Clauses & Complex Syntax',
  'Subjunctive Nuance & Discourse Markers',
];

/** `[last chapter, value]` steps; chapters past the last step get the `Infinity` value. */
const CEFR_STEPS = {
  beginner: [
    [30, 'Pre-A1'],
    [100, 'A1'],
    [200, 'A2'],
    [320, 'B1'],
    [430, 'B2'],
    [500, 'C1'],
    [Infinity, 'C1+'],
  ],
  intermediate: [
    [120, 'B1'],
    [300, 'B2'],
    [430, 'C1'],
    [Infinity, 'C2'],
  ],
  advanced: [
    [200, 'C1'],
    [400, 'C2'],
    [Infinity, 'C2+'],
  ],
  fluent: [
    [200, 'C2'],
    [Infinity, 'C2+'],
  ],
};

const WORD_COUNT_STEPS = {
  beginner: [
    [30, '1-3 words'],
    [100, '3-5 words'],
    [200, '5-8 words'],
    [320, '7-12 words'],
    [430, '10-16 words'],
    [Infinity, '12-22 words'],
  ],
  intermediate: [
    [120, '6-11 words'],
    [300, '9-15 words'],
    [430, '12-20 words'],
    [Infinity, '15-26 words'],
  ],
  advanced: [
    [200, '12-20 words'],
    [400, '15-26 words'],
    [Infinity, '18-32 words'],
  ],
  fluent: [
    [200, '15-25 words'],
    [350, '18-30 words'],
    [Infinity, '20-36 words'],
  ],
};

const stepValue = (steps, difficulty, chapterNumber) =>
  (steps[difficulty.toLowerCase()] ?? steps.fluent).find(([last]) => chapterNumber <= last)[1];

export const isGrammarChapter = (chapterNumber) => chapterNumber % 6 === 0;

export const cefrForChapter = (difficulty, chapterNumber) => stepValue(CEFR_STEPS, difficulty, chapterNumber);

export const wordCountRangeForChapter = (difficulty, chapterNumber) =>
  stepValue(WORD_COUNT_STEPS, difficulty, chapterNumber);

function planChapter(languageName, difficultyTier, chapterNumber) {
  const cefrLevel = cefrForChapter(difficultyTier, chapterNumber);
  const targetWordCountRange = wordCountRangeForChapter(difficultyTier, chapterNumber);
  const common = { chapterNumber, difficultyTier, cefrLevel, targetWordCountRange };

  if (isGrammarChapter(chapterNumber)) {
    const topic = GRAMMAR_TOPICS[(chapterNumber / 6 - 1) % GRAMMAR_TOPICS.length];
    return {
      ...common,
      chapterType: 'grammar',
      title: `Grammar Mastery: ${topic}`,
      description: `Dedicated 6th-level syntax & grammar deep-dive for ${languageName} (${cefrLevel}, ${targetWordCountRange}) consolidating Levels ${chapterNumber - 5}–${chapterNumber - 1}.`,
    };
  }

  const themes = STANDARD_THEMES[difficultyTier] ?? STANDARD_THEMES.beginner;
  const standardIndex = chapterNumber - 1 - Math.floor((chapterNumber - 1) / 6);
  const cycle = Math.floor(standardIndex / themes.length);
  const unit = Math.floor((chapterNumber - 1) / 10) + 1;
  return {
    ...common,
    chapterType: 'standard',
    title: `${themes[standardIndex % themes.length]}${cycle === 0 ? '' : ` • Part ${cycle + 1}`}`,
    description: `Unit ${unit} ${languageName} communication, listening, reading, and speaking at ${cefrLevel} (${targetWordCountRange}).`,
  };
}

/** Five themed chapters followed by one grammar chapter, repeated over the whole range. */
export const planChapters = (languageName, difficulty, startChapter, endChapter) =>
  Array.from({ length: Math.max(endChapter - startChapter + 1, 0) }, (_, index) =>
    planChapter(languageName, difficulty.toLowerCase(), startChapter + index),
  );
