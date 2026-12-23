import { CACHE_SCHEMA_VERSION } from '../models.js';
import { cefrForChapter, isGrammarChapter, wordCountRangeForChapter } from './chapters.js';

const isStarter = (cefrLevel) => cefrLevel === 'Pre-A1' || cefrLevel === 'A1';

const TRANSLITERATION_RULES = {
  ja: 'ALWAYS include Hiragana/Romaji in promptTransliteration, token transliteration, and newWordTransliteration for Japanese.',
  zh: 'ALWAYS include Pinyin with tone marks in promptTransliteration, token transliteration, and newWordTransliteration for Mandarin.',
  ko: 'ALWAYS include Revised Romanization in promptTransliteration, token transliteration, and newWordTransliteration for Korean.',
  ur: 'ALWAYS include Latin Romanization in promptTransliteration, token transliteration, and newWordTransliteration for Urdu, and use authentic Urdu Nastaliq/Arabic script whenever showing Urdu.',
};

const englishCourseDirectionRule = `DIRECTION RULE (English Course):
- Set direction="TARGET_MONO", promptLanguage="en", answerLanguage="en".
- Test English synonyms, natural replies, reading/listening comprehension, or idiom/sentence completion so promptText and expectedAnswer are NEVER the same identical string.`;

const starterDirectionRule = ({
  languageName,
  languageCode,
}) => `BIDIRECTIONAL TRANSLATION RULE (${languageName} <-> English, Pre-A1/A1):
- Mix BOTH directions in every lesson (~60% TARGET_TO_ENGLISH + ~40% ENGLISH_TO_TARGET).
- TARGET_TO_ENGLISH: promptLanguage="${languageCode}", answerLanguage="en", promptText is in ${languageName}, expectedAnswer MUST be strictly in English, promptInstruction="Translate this ${languageName} phrase into English".
- ENGLISH_TO_TARGET: promptLanguage="en", answerLanguage="${languageCode}", promptText is in English, expectedAnswer MUST be strictly in ${languageName}, promptInstruction="Translate this English phrase into ${languageName}".
- NEVER expect promptText itself as expectedAnswer, and NEVER use standalone identical cognates (like "name"->"Name" or "hotel"->"Hotel"); wrap cognates inside 2+ word phrases (e.g. "My name" -> "Mein Name").`;

const standardDirectionRule = ({
  languageName,
  languageCode,
  cefrLevel,
}) => `BIDIRECTIONAL TRANSLATION RULE (${languageName} <-> English, ${cefrLevel}):
- Balance 50% TARGET_TO_ENGLISH (promptLanguage="${languageCode}", answerLanguage="en") and 50% ENGLISH_TO_TARGET (promptLanguage="en", answerLanguage="${languageCode}").
- Include FREE_TYPE_TRANSLATE in BOTH directions alongside WORD_BANK_TRANSLATE, FILL_IN_THE_BLANK, LISTENING_TYPE, and SPOT_THE_MISTAKE (A2+).
- expectedAnswer & acceptedAnswers (2-5 natural variants) MUST strictly be in answerLanguage!`;

const GRAMMAR_CHAPTER_RULE =
  'This is a dedicated 6th-level GRAMMAR MASTERY chapter. At least 4 exercises MUST be FILL_IN_THE_BLANK, WORD_BANK_TRANSLATE, or SPOT_THE_MISTAKE (A2+) focusing on verb conjugation, syntax, particles/cases, or tense accuracy, opened by a MICRO_GRAMMAR_TIP.';

const STANDARD_CHAPTER_RULE =
  'This is a STANDARD chapter focusing on practical vocabulary, conversation, reading, and listening, WITH a concise MICRO_GRAMMAR_TIP card right before phrase building.';

/** What each lesson archetype has to contain. */
const ARCHETYPE_INSTRUCTIONS = [
  [
    ['VOCAB_INTRO'],
    ({ microTopic }) =>
      `Archetype VOCAB_INTRO: Open with 2 NEW_WORD_INTRO cards introducing NEW target words for '${microTopic}', followed by a MICRO_GRAMMAR_TIP, MATCH_PAIRS, bidirectional WORD_BANK_TRANSLATE, LISTENING_WORD_BANK, and a short comprehension check.`,
  ],
  [
    ['WORD_BUILDER'],
    () =>
      `Archetype WORD_BUILDER: Open with a concise MICRO_GRAMMAR_TIP, then focus on 3-4 WORD_BANK_TRANSLATE (both TARGET_TO_ENGLISH and ENGLISH_TO_TARGET), MATCH_PAIRS, and 1 MULTIPLE_CHOICE_CONTEXT.`,
  ],
  [
    ['MICRO_GRAMMAR', 'GRAMMAR_RULE_INTRO', 'EXPANDED_RULES'],
    ({ lessonArchetype }) =>
      `Archetype ${lessonArchetype}: Open with a clear MICRO_GRAMMAR_TIP, then 3 FILL_IN_THE_BLANK drills, 2 WORD_BANK_TRANSLATE drills, and 1 MULTIPLE_CHOICE_CONTEXT testing pattern accuracy.`,
  ],
  [
    ['LISTENING_LAB', 'LISTENING_DRILL', 'LISTENING_GRAMMAR', 'SPOKEN_SYNTAX_LAB'],
    ({ lessonArchetype }) =>
      `Archetype ${lessonArchetype}: Audio-first recognition! Include LISTENING_WORD_BANK, LISTENING_TYPE (using ttsText), LISTENING_COMPREHENSION (2-3 sentence spoken ttsText + 4 options), and 1 SPEAKING_PRACTICE.`,
  ],
  [
    ['READING_CORNER', 'READING_GRAMMAR', 'APPLIED_READING'],
    ({ lessonArchetype, cefrLevel }) =>
      `Archetype ${lessonArchetype}: Feature at least 1 dedicated READING_PASSAGE (authentic note, chat, menu, sign, or email scaled to ${cefrLevel} with passageTitle, passageGenre, passageText, passageGloss, and comprehension options), plus bidirectional translation drills.`,
  ],
  [
    ['READING_LISTENING_MIX'],
    ({ microTopic }) =>
      `Archetype READING_LISTENING_MIX: Combine 1 READING_PASSAGE + 1 LISTENING_COMPREHENSION + 1 LISTENING_WORD_BANK + 2 bidirectional translation drills around '${microTopic}'.`,
  ],
  [
    ['CONVERSATION_PRACTICE', 'CONVERSATION_DRILL', 'SCENARIO_PRACTICE'],
    ({ lessonArchetype }) =>
      `Archetype ${lessonArchetype}: Focus on realistic situational replies using a 4-turn DIALOGUE_STORY, 1 SPEAKING_PRACTICE, 1 MULTIPLE_CHOICE_CONTEXT, and bidirectional WORD_BANK_TRANSLATE.`,
  ],
  [
    ['BIDIRECTIONAL_DRILL'],
    () =>
      `Archetype BIDIRECTIONAL_DRILL: Strictly alternate TARGET_TO_ENGLISH and ENGLISH_TO_TARGET across WORD_BANK_TRANSLATE, FREE_TYPE_TRANSLATE, FILL_IN_THE_BLANK, and MATCH_PAIRS.`,
  ],
  [
    ['SPEAKING_STUDIO'],
    () =>
      `Archetype SPEAKING_STUDIO: Emphasize pronunciation with 2 SPEAKING_PRACTICE items, 1 LISTENING_WORD_BANK, 1 LISTENING_TYPE, and 2 phrase drills.`,
  ],
  [
    ['GRAMMAR_IN_CONTEXT', 'CONJUGATION_DRILL', 'CLOZE_BUILDER', 'SYNTAX_TRANSFORMS', 'GRAMMAR_BUILDER'],
    ({ lessonArchetype, cefrLevel }) =>
      `Archetype ${lessonArchetype}: Open with MICRO_GRAMMAR_TIP, then include 3 FILL_IN_THE_BLANK, ${isStarter(cefrLevel) ? '2 WORD_BANK_TRANSLATE' : '1 SPOT_THE_MISTAKE + 1 WORD_BANK_TRANSLATE'}, and 1 FREE_TYPE_TRANSLATE.`,
  ],
  [
    ['SPOT_THE_MISTAKE'],
    () =>
      `Archetype SPOT_THE_MISTAKE: Include at least 2 SPOT_THE_MISTAKE exercises (with mistakeSentenceTokens marking exactly 1 wrong token), 2 FILL_IN_THE_BLANK, and 2 FREE_TYPE_TRANSLATE.`,
  ],
  [
    ['DIALOGUE_STORY', 'STORY_DIALOGUE'],
    () =>
      `Archetype DIALOGUE_STORY: Center on a 4-6 turn DIALOGUE_STORY (natural character A/B conversation with per-turn promptGloss + comprehension options), plus LISTENING_COMPREHENSION and follow-up drills.`,
  ],
  [
    ['SECTION_REVIEW', 'SPEED_REVIEW'],
    ({ lessonArchetype, microTopic }) =>
      `Archetype ${lessonArchetype}: Rapid recall mixing MATCH_PAIRS, MULTIPLE_CHOICE_CONTEXT, bidirectional WORD_BANK_TRANSLATE, FILL_IN_THE_BLANK, and FREE_TYPE_TRANSLATE across '${microTopic}' with zero intro fluff.`,
  ],
  [
    ['CHAPTER_CHECKPOINT'],
    () =>
      `Archetype CHAPTER_CHECKPOINT (Lesson 15): Capstone mix with READING_PASSAGE or DIALOGUE_STORY, LISTENING_COMPREHENSION, FILL_IN_THE_BLANK, and FREE_TYPE_TRANSLATE (both directions).`,
  ],
];

const mixedPracticeInstruction = ({ lessonArchetype }) =>
  `Archetype ${lessonArchetype}: Rotate MULTIPLE_CHOICE_CONTEXT, bidirectional WORD_BANK_TRANSLATE, MATCH_PAIRS, LISTENING_WORD_BANK, FILL_IN_THE_BLANK, and SPEAKING_PRACTICE.`;

const starterScalingRule = (
  { cefrLevel, wordCountRange, microTopic },
  taughtWords,
) => `CEFR SCALING & ZERO-ASSUMPTION SCAFFOLDING (${cefrLevel}, target length: ${wordCountRange}):
Previously taught words: [${taughtWords}].
1) Introduce ONLY 2-4 words specific to "${microTopic}" before asking the learner to build phrases.
2) Keep sentence complexity strictly within "${wordCountRange}" for ${cefrLevel}!
3) Insert a concise 'micro_grammar_tip' card before multi-word sentence construction.`;

const standardScalingRule = (
  { cefrLevel, wordCountRange },
  taughtWords,
) => `CEFR SCALING (${cefrLevel}, target length: ${wordCountRange}):
Previously taught context: [${taughtWords}]. Keep phrasing natural and calibrated to ${cefrLevel} (${wordCountRange}).`;

const englishCourseGlossRule = `INTERACTIVE GLOSS RULE (English Course):
- Populate "promptGloss": {"sentence": "...", "sentenceLanguage": "en", "glossLanguage": "en", "tokens": [...], "phraseGroups": [...]}.
- Each token needs {"index": 0, "word": "...", "meaning": "concise 1-3 word learner definition/synonym", "partOfSpeech": "noun|verb|...", "phraseGroupId": null or "p1"}.
- For 2-3 word idioms/phrasal verbs ("wake up", "give up"), add a phraseGroup with combinedMeaning & optional literalNote.`;

const glossRule = ({ languageName }) => `BIDIRECTIONAL WORD & PHRASE GLOSS RULE (CRITICAL):
- Populate "promptGloss" ONLY (do NOT duplicate it into wordBreakdown/phraseGroups):
  - If promptText is in ${languageName}: EVERY token's meaning and phraseGroup combinedMeaning MUST be in English (+ transliteration for ja/zh/ko/ur).
  - If promptText is in English (ENGLISH_TO_TARGET): EVERY English token's meaning and phraseGroup combinedMeaning MUST be its ${languageName} translation!
- ANTI-SENTENCE-DUMP RULE: On sentences with 4+ words, NEVER put the full sentence translation as a single word's "meaning"! Each word token gets ONLY its own word-level meaning. Use "phraseGroups" (2-4 grouped tokenIndices with shared phraseGroupId like "p1") whenever 2-4 words form an idiom or multi-word unit.`;

const listOr = (items, separator, fallback) => (items.length > 0 ? items.join(separator) : fallback);

function directionRuleFor(lesson) {
  if (lesson.languageCode === 'en') return englishCourseDirectionRule;
  return isStarter(lesson.cefrLevel) ? starterDirectionRule(lesson) : standardDirectionRule(lesson);
}

function scalingRuleFor(lesson) {
  const taughtWords = listOr(
    lesson.introducedVocab.slice(-80),
    ', ',
    'None yet — introduce only the target words assigned to this lesson cleanly.',
  );
  const isBeginner = lesson.cefrLevel === 'Pre-A1' || lesson.difficultyTier === 'beginner';
  return (isBeginner ? starterScalingRule : standardScalingRule)(lesson, taughtWords);
}

/**
 * @param lesson the lesson's place in the curriculum
 * @param forbiddenPrompts normalised prompts that earlier lessons already used
 * @param correctiveFeedback what was wrong with the previous attempt, if there was one
 */
export function lessonPrompt(lesson, targetWords, forbiddenPrompts, correctiveFeedback) {
  const {
    languageCode,
    languageName,
    difficultyTier,
    chapterNumber,
    chapterTitle,
    chapterType,
    cefrLevel,
    wordCountRange,
    lessonNumber,
    lessonTitle,
    lessonArchetype,
    microTopic,
  } = lesson;
  const directionRule = directionRuleFor(lesson);
  const archetypeInstruction = (
    ARCHETYPE_INSTRUCTIONS.find(([names]) => names.includes(lessonArchetype))?.[1] ?? mixedPracticeInstruction
  )(lesson);
  const beginnerArcRule = scalingRuleFor(lesson);
  const grammarRule = chapterType === 'grammar' ? GRAMMAR_CHAPTER_RULE : STANDARD_CHAPTER_RULE;
  const translitRule =
    TRANSLITERATION_RULES[languageCode] ?? 'Set promptTransliteration to null unless helpful.';
  const wordBreakdownRule = languageCode === 'en' ? englishCourseGlossRule : glossRule(lesson);
  const assignedWordsSnippet = listOr(
    targetWords,
    ', ',
    `Choose 3-5 fresh words specifically matching '${microTopic}' (${cefrLevel}) that do NOT duplicate sibling lessons.`,
  );
  const forbiddenSnippet = listOr(forbiddenPrompts.slice(0, 120), ' | ', 'None yet.');
  const retryBanner = correctiveFeedback
    ? `\nCORRECTION REQUIRED FROM PREVIOUS ATTEMPT:\n${correctiveFeedback}\n`
    : '';

  return `Create an interactive Duolingo-style language lesson in strict JSON for OpenWord.
Target Language: ${languageName} (code=${languageCode})
Difficulty Tier: ${difficultyTier} | CEFR Band: ${cefrLevel} | Sentence Length: ${wordCountRange}
Level/Chapter: ${chapterNumber} — "${chapterTitle}" (${chapterType})
Lesson ${lessonNumber}/15 — Title: "${lessonTitle}" | Archetype: ${lessonArchetype}
Assigned Micro-Topic: "${microTopic}"
Assigned Target Words for THIS Lesson ONLY: [${assignedWordsSnippet}]

STRICT DEDUPLICATION RULE:
- ALREADY USED PROMPTS IN EARLIER LESSONS OF THIS CHAPTER (DO NOT REPEAT OR CLOSELY PARAPHRASE ANY OF THESE): [${forbiddenSnippet}]
- Every exercise in this lesson must have a unique prompt and test "${microTopic}".
${retryBanner}
${directionRule}
${archetypeInstruction}
${beginnerArcRule}
${grammarRule}
${translitRule}
${wordBreakdownRule}

CRITICAL NON-SPOILER GUIDE RULE:
- EVERY exercise MUST carry a unique "questionGuide": {"title": "...", "hint": "...", "patternExample": "...", "keyRule": "..."}.
- NEVER include the exact target answer ("expectedAnswer") or verbatim solution inside questionGuide.hint, title, or patternExample!

Return ONLY compact valid JSON matching this structure (OMIT unused fields instead of outputting null):
{
  "schemaVersion": ${CACHE_SCHEMA_VERSION},
  "guidebook": {
    "summary": "2-sentence summary of what this level teaches.",
    "rules": [
      {
        "title": "Rule Name",
        "explanation": "1-sentence explanation.",
        "exampleTarget": "Phrase in ${languageName}",
        "exampleEnglish": "English meaning"
      }
    ]
  },
  "exercises": [
    {
      "id": "ex1",
      "type": "NEW_WORD_INTRO | MICRO_GRAMMAR_TIP | WORD_BANK_TRANSLATE | FREE_TYPE_TRANSLATE | MULTIPLE_CHOICE_CONTEXT | MATCH_PAIRS | FILL_IN_THE_BLANK | LISTENING_WORD_BANK | LISTENING_TYPE | LISTENING_COMPREHENSION | READING_PASSAGE | DIALOGUE_STORY | SPEAKING_PRACTICE | SPOT_THE_MISTAKE",
      "promptLanguage": "${languageCode} or en",
      "answerLanguage": "en or ${languageCode}",
      "direction": "TARGET_TO_ENGLISH | ENGLISH_TO_TARGET | TARGET_MONO",
      "promptInstruction": "Clear UI instruction matching direction",
      "promptText": "Exact question or target sentence",
      "expectedAnswer": "Exact canonical answer strictly in answerLanguage (or 'continue' for intro/tip, 'matched' for MATCH_PAIRS)",
      "acceptedAnswers": ["canonical", "valid synonym or alternate phrasing"],
      "ttsText": "Spoken ${languageName} phrase (required for LISTENING_*, NEW_WORD_INTRO, SPEAKING_PRACTICE)",
      "options": ["opt1", "opt2", "opt3", "opt4"],
      "wordBank": ["word1", "word2", "distractor"],
      "pairs": [{"id": "p1", "left": "target", "right": "english"}],
      "passageTitle": "Only for READING_PASSAGE",
      "passageGenre": "note | chat | menu | sign | email",
      "passageText": "Only for READING_PASSAGE",
      "passageGloss": {"sentence": "...", "sentenceLanguage": "${languageCode}", "glossLanguage": "en", "tokens": [...], "phraseGroups": [...]},
      "dialogue": [{"speaker": "A", "targetLine": "...", "englishLine": "...", "promptGloss": {"sentence": "...", "sentenceLanguage": "${languageCode}", "glossLanguage": "en", "tokens": [...], "phraseGroups": [...]}}],
      "mistakeSentenceTokens": [{"tokenIndex": 0, "text": "word", "isWrong": false}],
      "grammarNote": "1-sentence tip shown on feedback",
      "newWordTarget": "Single target word (only for NEW_WORD_INTRO)",
      "newWordMeaning": "Clear English meaning (only for NEW_WORD_INTRO)",
      "newWordPartOfSpeech": "noun | verb | greeting | adjective",
      "microGrammarTitle": "Only for MICRO_GRAMMAR_TIP",
      "microGrammarBody": "1-2 sentence rule (only for MICRO_GRAMMAR_TIP)",
      "microGrammarExample": "Short example (only for MICRO_GRAMMAR_TIP)",
      "promptGloss": {
        "sentence": "Exact promptText",
        "sentenceLanguage": "${languageCode} or en",
        "glossLanguage": "en or ${languageCode}",
        "tokens": [
          {"index": 0, "word": "token1", "meaning": "single-word meaning", "partOfSpeech": "noun", "phraseGroupId": "p1"}
        ],
        "phraseGroups": [
          {"id": "p1", "tokenIndices": [0, 1], "phraseText": "token1 token2", "combinedMeaning": "idiomatic meaning", "literalNote": null}
        ]
      },
      "questionGuide": {"title": "Unique tip title", "hint": "Non-spoiler clue", "patternExample": "Different example showing pattern", "keyRule": "Concise rule"},
      "taughtWords": ["word1", "word2"]
    }
  ]
}

Requirements:
- Generate 6-7 varied items in exercises (keep JSON concise and valid).
- Omit fields that don't apply to a given exercise type.
- For NEW_WORD_INTRO and MICRO_GRAMMAR_TIP, set expectedAnswer="continue".
- For MATCH_PAIRS, set expectedAnswer="matched" and include 4-5 pairs.
- For WORD_BANK_TRANSLATE and LISTENING_WORD_BANK, wordBank MUST contain every token needed to form expectedAnswer (plus 1-3 distractors).
- For MULTIPLE_CHOICE_CONTEXT, LISTENING_COMPREHENSION, READING_PASSAGE, and SPOT_THE_MISTAKE, options MUST contain 3-4 choices including exact expectedAnswer.`;
}

export function unitBlueprintPrompt({ languageCode, languageName, difficultyTier }, template) {
  const { blockStartChapter: blockStart, blockEndChapter: blockEnd } = template;
  const scheduleDescription = template.chapters
    .map(({ chapterNumber, lessons }) => {
      const type = isGrammarChapter(chapterNumber) ? 'grammar' : 'standard';
      const cefr = cefrForChapter(difficultyTier, chapterNumber);
      const length = wordCountRangeForChapter(difficultyTier, chapterNumber);
      const archetypes = lessons.map((it) => `${it.lessonNumber}:${it.archetype}`).join(', ');
      return `Chapter ${chapterNumber} [type=${type}, cefr=${cefr}, length=${length}] -> lessons [${archetypes}]`;
    })
    .join('\n');

  return `You are designing a cohesive 10-chapter curriculum unit (Chapters ${blockStart} to ${blockEnd}) for OpenWord.
Language: ${languageName} (code=${languageCode})
Difficulty Tier: ${difficultyTier}
Notice:
- Chapters % 6 == 0 are dedicated GRAMMAR MASTERY chapters; all others are STANDARD real-world chapters.
- Every chapter in this 10-chapter unit MUST have a UNIQUE real-world theme and a NON-OVERLAPPING target vocabulary cluster.
- Inside EACH chapter, pre-assign ALL 15 lessons distinct, non-repeating titles, distinct microTopic descriptions, 3-5 unique targetWords (vocabulary or grammar tokens specific to that lesson), and preserve the exact lesson archetype listed below.
- ZERO overlap of targetWords or lesson topics across the 15 lessons of a chapter or across neighboring chapters.

Target Unit Schedule:
${scheduleDescription}

Return ONLY valid JSON matching:
{
  "blockStartChapter": ${blockStart},
  "blockEndChapter": ${blockEnd},
  "chapters": [
    {
      "chapterNumber": ${blockStart},
      "themeTitle": "Short crisp chapter title",
      "description": "1-sentence chapter objective",
      "vocabCluster": ["word1", "word2", "word3", "..."],
      "lessons": [
        {
          "lessonNumber": 1,
          "title": "Distinct short lesson title",
          "microTopic": "Specific micro-topic taught ONLY in this lesson",
          "archetype": "VOCAB_INTRO",
          "targetWords": ["word1", "word2", "word3"]
        }
      ]
    }
  ]
}`;
}

export const explainMistakePrompt = ({
  languageName,
  promptText,
  userAnswer,
  correctAnswer,
  grammarNote,
}) => `You are an encouraging ${languageName} language tutor on OpenWord.
The learner answered a prompt incorrectly:
- Prompt: ${promptText}
- Learner's answer: ${userAnswer}
- Correct answer: ${correctAnswer}
- Hint: ${grammarNote ?? 'None'}

Return JSON: {"explanation": "2 concise, friendly sentences explaining WHY the correct answer works (grammar rule, word order, or nuance)."}`;

export const extensionPrompt = ({
  languageName,
  difficulty,
  startChapter,
  endChapter,
  recentTopics,
}) => `Generate 100 advanced escalating chapter themes for a ${languageName} learner who completed Level ${startChapter - 1} at "${difficulty}" tier.
Recent topics: ${recentTopics.slice(-8).join('; ')}.
Every 6th chapter (chapterNumber % 6 == 0) MUST have chapterType="grammar" and focus on advanced syntax/grammar; others have chapterType="standard".
Return JSON: {"items": [{"chapterNumber": ${startChapter}, "title": "...", "description": "..."}, ...]} for all chapters ${startChapter}..${endChapter}.
Keep titles under 55 chars and descriptions under 110 chars.`;
