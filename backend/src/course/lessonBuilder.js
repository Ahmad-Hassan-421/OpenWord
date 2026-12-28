import { CACHE_SCHEMA_VERSION, lessonPayload } from '../models.js';
import { comparable } from '../textNormalize.js';
import { capitalize } from '../util.js';
import { POS_NAMES, usageNote } from './usageNotes.js';

/**
 * Turns a stored chapter into its ten lessons. The plan never changes: meet a few words, use them in
 * sentences, see the grammar behind them, then hear, read, say and review them. The same chapter always
 * gives the same lesson.
 */
export const LESSON_PLAN = [
  {
    title: 'New words',
    archetype: 'VOCABULARY',
    topic: (c) => `Meet ${firstHalf(c.words).map(target).join(', ')}`,
  },
  {
    title: 'Make sentences',
    archetype: 'SENTENCES',
    topic: (c) => `Use ${firstHalf(c.words).map(target).join(', ')}`,
  },
  { title: 'Grammar', archetype: 'GRAMMAR', topic: (c) => c.g?.t ?? 'Word order' },
  {
    title: 'More new words',
    archetype: 'VOCABULARY',
    topic: (c) => `Meet ${secondHalf(c.words).map(target).join(', ')}`,
  },
  {
    title: 'More sentences',
    archetype: 'SENTENCES',
    topic: (c) => `Use ${secondHalf(c.words).map(target).join(', ')}`,
  },
  { title: 'Listening', archetype: 'LISTENING', topic: () => 'Understand it by ear' },
  {
    title: 'Reading',
    archetype: 'READING',
    topic: (c) => (c.story ? `Story: ${c.story.title}` : 'Read and understand'),
  },
  { title: 'Speaking', archetype: 'SPEAKING', topic: () => 'Say it out loud' },
  { title: 'Review', archetype: 'REVIEW', topic: () => 'Bring back earlier words' },
  { title: 'Checkpoint', archetype: 'CHECKPOINT', topic: (c) => `Show what you know: ${c.title}` },
];

const target = (word) => word.w;
const half = (words) => Math.ceil(words.length / 2);
const firstHalf = (words) => words.slice(0, half(words));
const secondHalf = (words) => words.slice(half(words));

/** Written without spaces between the words. */
const UNSPACED = new Set(['ja', 'zh']);
const EDGE_PUNCTUATION = /^[\s¿¡"“”«»„'‘’(「『《…–—-]+|[\s.,!?;:"“”«»)。、，．；！？：؟۔،؛」』》…–—-]+$/gu;
const strip = (token) => token.replace(EDGE_PUNCTUATION, '');
const MAX_TILES = 14;
const GAP = '_____';

function seededRandom(seed) {
  let state = 2166136261;
  for (const char of seed) state = Math.imul(state ^ char.charCodeAt(0), 16777619);
  return () => {
    state = (state + 0x6d2b79f5) | 0;
    let t = Math.imul(state ^ (state >>> 15), 1 | state);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

const contentWords = (meaning) =>
  comparable(meaning)
    .split(' ')
    .filter((it) => it && !['to', 'a', 'the', 'be', 'of', 'in'].includes(it));

/** Two meanings that share a word ("to go", "to go out") must not be offered against each other. */
const isTooClose = (a, b) => {
  if (comparable(a) === comparable(b)) return true;
  const words = new Set(contentWords(a));
  return contentWords(b).some((it) => words.has(it));
};

export function buildLesson(chapter, { languageCode, languageName }, lessonNumber) {
  const isEnglish = languageCode === 'en';
  const isUnspaced = UNSPACED.has(languageCode);
  const random = seededRandom(`${languageCode}:${chapter.ladderNumber}:${lessonNumber}`);
  const shuffle = (items) => {
    const result = [...items];
    for (let i = result.length - 1; i > 0; i--) {
      const j = Math.floor(random() * (i + 1));
      [result[i], result[j]] = [result[j], result[i]];
    }
    return result;
  };
  const { words, gloss, g: grammar } = chapter;
  const wordA = firstHalf(words);
  const wordB = secondHalf(words);
  const everySentence = [...chapter.sents, ...chapter.rs, ...chapter.gs];
  const sentencesOf = (word) => word.s.map((it) => ({ ...chapter.sents[it], word }));

  // ---------------------------------------------------------------- pieces of a sentence
  const tokensOf = (s) =>
    (s.k ?? s.t.split(/\s+/)).map((raw) => ({ raw, word: strip(raw) })).filter(({ word }) => word !== '');

  function glossOf(sentence) {
    const tokens = tokensOf(sentence).flatMap(({ word }) => {
      const found = gloss[word.toLowerCase()];
      if (!found) return [];
      const [meaning, base, transliteration] = found;
      return [
        {
          word,
          meaning: base && !isEnglish ? `${meaning}  ·  ${base}` : meaning,
          transliteration: transliteration || null,
        },
      ];
    });
    return {
      sentence: sentence.t,
      sentenceLanguage: languageCode,
      glossLanguage: 'en',
      tokens: tokens.map((token, index) => ({ ...token, index })),
      phraseGroups: [],
    };
  }

  /** Words that also occur in small letters somewhere may lose the capital of the first place. */
  const lowerTarget = new Set(
    everySentence.flatMap((s) =>
      tokensOf(s)
        .slice(1)
        .map((it) => it.word),
    ),
  );
  const lowerEnglish = new Set([
    ...everySentence.flatMap((s) => s.e.split(/\s+/).slice(1).map(strip)),
    ..."the a an my your his her our their this that these those it he she we they you who what where when why how there is are do does did can could will would please no not if some all let don't have has was were".split(
      ' ',
    ),
  ]);
  const uncapitalize = (word, known) =>
    known.has(word.toLowerCase()) && word !== 'I' ? word.toLowerCase() : word;
  const englishTiles = (text) =>
    text
      .split(/\s+/)
      .map(strip)
      .filter(Boolean)
      .map((it, i) => (i === 0 ? uncapitalize(it, lowerEnglish) : it));
  const targetTiles = (s) =>
    tokensOf(s).map(({ word }, i) => (i === 0 ? uncapitalize(word, lowerTarget) : word));

  function wordBank(tiles, pool) {
    const taken = new Set(tiles.map((it) => it.toLowerCase()));
    const extras = [];
    // Without spaces, an extra tile that is a part of the answer could be mistaken for one of its own.
    const whole = isUnspaced ? tiles.join('').toLowerCase() : null;
    for (const word of shuffle(pool)) {
      const key = word.toLowerCase();
      if (taken.has(key) || whole?.includes(key)) continue;
      taken.add(key);
      extras.push(word);
      if (extras.length === Math.min(4, Math.max(2, Math.ceil(tiles.length / 3)))) break;
    }
    return shuffle([...tiles, ...extras]);
  }
  const englishPool = everySentence.flatMap((s) => englishTiles(s.e));
  const targetPool = everySentence.flatMap(targetTiles);

  /** The right answer with two or three wrong ones that no translation could make right. */
  function choices(answer, candidates, { count = 3, isClose = isTooClose } = {}) {
    const wrong = [];
    for (const it of candidates) {
      if (!it || isClose(it, answer) || wrong.some((other) => comparable(other) === comparable(it))) continue;
      wrong.push(it);
      if (wrong.length === count) break;
    }
    return shuffle([answer, ...wrong]);
  }
  const meaningsLike = (word) => {
    const others = chapter.neighbours.filter((it) => it.w !== word.w && !isTooClose(it.m2 ?? '-', word.m));
    const sameKind = others.filter((it) => it.p === word.p);
    return [...shuffle(sameKind), ...shuffle(others)];
  };
  const sameSentence = (a, b) => comparable(a) === comparable(b);

  // ---------------------------------------------------------------- exercises
  const exercises = [];
  const add = (type, fields) => {
    const ex = {
      id: `l${lessonNumber}_e${exercises.length + 1}`,
      type,
      instruction: '',
      prompt: '',
      promptLanguage: languageCode,
      answerLanguage: isEnglish ? 'en' : 'en',
      direction: isEnglish ? 'TARGET_MONO' : 'TARGET_TO_ENGLISH',
      options: [],
      wordBank: [],
      acceptedAnswers: [],
      ...fields,
    };
    ex.promptText = ex.prompt;
    ex.promptInstruction = ex.instruction;
    ex.expectedAnswer = ex.correctAnswer;
    exercises.push(ex);
  };
  const toTarget = isEnglish
    ? {}
    : { promptLanguage: 'en', answerLanguage: languageCode, direction: 'ENGLISH_TO_TARGET' };
  const inTarget = { answerLanguage: languageCode, direction: 'TARGET_MONO' };
  const guideFor = (word) =>
    word && {
      title: `How to use “${word.w}”`,
      hint: usageNote(languageCode, word) || `It means “${word.m}”.`,
      patternExample: chapter.sents[word.s[0]]?.t ?? null,
      keyRule: isEnglish ? null : `${word.w} = ${word.m}${word.m2 ? `, ${word.m2}` : ''}`,
    };
  const grammarGuide = grammar && {
    title: grammar.t,
    hint: grammar.x,
    patternExample: grammar.ex,
    keyRule: isEnglish ? null : grammar.en,
  };

  function introduce(word) {
    const example = chapter.sents[word.s[0]];
    add('NEW_WORD_INTRO', {
      instruction: 'New word',
      prompt: word.w,
      ttsText: word.y ?? word.w,
      correctAnswer: 'continue',
      newWordTarget: word.w,
      newWordTransliteration: [word.y, word.r].filter(Boolean).join(' · ') || null,
      newWordMeaning: word.m2 ? `${word.m} · ${word.m2}` : word.m,
      newWordPartOfSpeech: POS_NAMES[word.p] ?? null,
      newWordUsageExample: example?.t ?? null,
      newWordUsageEnglish: example?.e || null,
      grammarNote: usageNote(languageCode, word) || null,
      promptGloss: example ? glossOf(example) : null,
      taughtWords: [word.w],
    });
  }
  function matchPairs(list) {
    const unique = list.filter(
      (it, i) =>
        list.findIndex((other) => other.w === it.w || comparable(other.m) === comparable(it.m)) === i,
    );
    if (unique.length < 3) return;
    add('MATCH_PAIRS', {
      instruction: 'Tap the matching pairs',
      prompt: 'Match each word with its meaning',
      correctAnswer: 'matched',
      pairs: unique.slice(0, 5).map(({ w, m }, i) => ({ id: `p${i + 1}`, left: w, right: m })),
    });
  }
  function chooseMeaning(word) {
    add('MULTIPLE_CHOICE_CONTEXT', {
      instruction: 'What does this word mean?',
      prompt: word.w,
      promptTransliteration: word.r ?? null,
      ttsText: word.y ?? word.w,
      correctAnswer: word.m,
      options: choices(
        word.m,
        meaningsLike(word).map((it) => it.m),
      ),
      isCognate: comparable(word.w) === comparable(word.m),
      questionGuide: guideFor(word),
      grammarNote: usageNote(languageCode, word) || null,
    });
  }
  function chooseWord(word) {
    add('MULTIPLE_CHOICE_CONTEXT', {
      ...toTarget,
      instruction: isEnglish ? 'Which word is it?' : `How do you say this in ${languageName}?`,
      prompt: word.m,
      correctAnswer: word.w,
      options: choices(
        word.w,
        meaningsLike(word)
          .filter((it) => !isTooClose(it.m, word.m))
          .map((it) => it.w),
        { isClose: sameSentence },
      ),
      isCognate: comparable(word.w) === comparable(word.m),
      questionGuide: guideFor(word),
      grammarNote: usageNote(languageCode, word) || null,
    });
  }
  function hearWord(word) {
    // 他 and 她 sound the same, so they cannot be told apart by ear.
    const others = meaningsLike(word).filter((it) => !word.r || it.r !== word.r);
    add('LISTENING_COMPREHENSION', {
      instruction: isEnglish ? 'Which word do you hear?' : 'Listen. What does it mean?',
      prompt: 'Listen carefully',
      ttsText: word.y ?? word.w,
      correctAnswer: isEnglish ? word.w : word.m,
      options: isEnglish
        ? choices(
            word.w,
            others.map((it) => it.w),
            { isClose: sameSentence },
          )
        : choices(
            word.m,
            others.map((it) => it.m),
          ),
      grammarNote: `${word.w}${word.r ? ` (${word.r})` : ''} = ${word.m}`,
    });
  }

  const canTile = (tiles) =>
    tiles.length >= 2 && tiles.length <= MAX_TILES && !tiles.some((it) => /[．；;：]/.test(it));
  const meaningNote = (s) => (s.word ? usageNote(languageCode, s.word) : s.h ? grammar?.x : null) || null;

  function buildEnglish(s) {
    const tiles = englishTiles(s.e);
    if (isEnglish) return hearAndBuild(s);
    if (!canTile(tiles)) return chooseTranslation(s);
    add('WORD_BANK_TRANSLATE', {
      instruction: 'Translate into English',
      prompt: s.t,
      promptTransliteration: s.r ?? null,
      ttsText: s.t,
      correctAnswer: s.e,
      acceptedAnswers: s.a ?? [],
      wordBank: wordBank(tiles, englishPool),
      isCognate: comparable(s.t) === comparable(s.e),
      promptGloss: glossOf(s),
      questionGuide: guideFor(s.word) ?? (s.h ? grammarGuide : null),
      grammarNote: meaningNote(s),
    });
  }
  function buildTarget(s) {
    if (isEnglish) return hearAndBuild(s);
    const tiles = targetTiles(s);
    if (!canTile(tiles)) return chooseTranslation(s);
    add('WORD_BANK_TRANSLATE', {
      ...toTarget,
      instruction: `Say it in ${languageName}`,
      prompt: s.e,
      correctAnswer: isUnspaced ? tiles.join('') : s.t,
      acceptedAnswers: s.b ?? [],
      wordBank: wordBank(tiles, targetPool),
      isCognate: comparable(s.t) === comparable(s.e),
      questionGuide: guideFor(s.word) ?? (s.h ? grammarGuide : null),
      grammarNote: meaningNote(s),
    });
  }
  function hearAndBuild(s) {
    const tiles = targetTiles(s);
    if (!canTile(tiles)) return hearSentence(s);
    add('LISTENING_WORD_BANK', {
      ...inTarget,
      instruction: 'Tap the words you hear',
      prompt: 'Listen carefully',
      promptTransliteration: s.r ?? null,
      ttsText: s.t,
      correctAnswer: isUnspaced ? tiles.join('') : s.t,
      wordBank: wordBank(tiles, targetPool),
      promptGloss: glossOf(s),
      grammarNote: s.e || null,
      englishHint: s.e || null,
    });
  }
  function hearAndType(s) {
    if (isUnspaced || tokensOf(s).length > 7) return hearAndBuild(s);
    add('LISTENING_TYPE', {
      ...inTarget,
      instruction: 'Type what you hear',
      prompt: 'Listen carefully',
      ttsText: s.t,
      correctAnswer: s.t,
      grammarNote: s.e || null,
      englishHint: s.e || null,
    });
  }
  function hearSentence(s) {
    add('LISTENING_COMPREHENSION', {
      ...(isEnglish ? inTarget : {}),
      instruction: isEnglish ? 'Which sentence do you hear?' : 'Listen. What does it mean?',
      prompt: 'Listen carefully',
      ttsText: s.t,
      correctAnswer: isEnglish ? s.t : s.e,
      options: isEnglish
        ? choices(s.t, shuffle(everySentence.map((it) => it.t)), { count: 2, isClose: sameSentence })
        : choices(s.e, shuffle(everySentence.map((it) => it.e)), { count: 2, isClose: sameSentence }),
      grammarNote: s.t,
    });
  }
  function chooseTranslation(s) {
    if (isEnglish) return hearSentence(s);
    add('MULTIPLE_CHOICE_CONTEXT', {
      instruction: 'What does this sentence mean?',
      prompt: s.t,
      promptTransliteration: s.r ?? null,
      ttsText: s.t,
      correctAnswer: s.e,
      options: choices(s.e, shuffle(everySentence.map((it) => it.e)), { count: 2, isClose: sameSentence }),
      isCognate: comparable(s.t) === comparable(s.e),
      promptGloss: glossOf(s),
      questionGuide: guideFor(s.word) ?? (s.h ? grammarGuide : null),
      grammarNote: meaningNote(s),
    });
  }
  /** The sentence is played, so only the option that is really in it is right. */
  function fillGap(s) {
    if (!s.h) return false;
    const [start, end] = s.h;
    const answer = s.t.slice(start, end);
    add('FILL_IN_THE_BLANK', {
      ...inTarget,
      instruction: 'Listen and fill the gap',
      prompt: `${s.t.slice(0, start)}${GAP}${s.t.slice(end)}`,
      ttsText: s.t,
      correctAnswer: answer,
      options: choices(answer, s.x, { isClose: (a, b) => a.toLowerCase() === b.toLowerCase() }),
      questionGuide: grammarGuide,
      grammarNote: grammar.x,
      englishHint: s.e || null,
    });
    return true;
  }
  /** One word is swapped for another of the same kind; the English says what the sentence should mean. */
  function findMistake(list) {
    for (const s of isEnglish ? [] : list) {
      const tokens = tokensOf(s);
      if (tokens.length < 3 || tokens.length > 9) continue;
      for (const [index, { raw, word }] of tokens.entries()) {
        if (word === 'です' || word === '是') continue;
        const right = chapter.neighbours.find(
          (it) => bare(it) === word && ['NOUN', 'ADJ', 'VERB', 'ADV'].includes(it.p),
        );
        if (!right) continue;
        const swaps = shuffle(chapter.neighbours).filter(
          (it) =>
            it.p === right.p &&
            article(it) === article(right) &&
            !isTooClose(it.m, right.m) &&
            !tokens.some((token) => token.word === bare(it)),
        );
        if (swaps.length < 2) continue;
        const wrong = bare(swaps[0]);
        const shown = tokens.map((it, i) => (i === index ? raw.replace(word, wrong) : it.raw));
        add('SPOT_THE_MISTAKE', {
          ...inTarget,
          instruction: 'One word is wrong. Find it and fix it.',
          prompt: `It should mean: ${s.e}`,
          promptLanguage: 'en',
          correctAnswer: word,
          options: shuffle([word, wrong, bare(swaps[1])]),
          mistakeSentenceTokens: shown.map((text, i) => ({ tokenIndex: i, text, isWrong: i === index })),
          grammarNote: `${wrong} = ${swaps[0].m}. ${word} = ${right.m}.`,
          englishHint: s.e,
        });
        return true;
      }
    }
    return false;
  }
  const ARTICLE = /^(?:(der|die|das|el|la|le|il|lo|o|a) |(l'))/;
  const bare = (word) =>
    ['de', 'es', 'fr', 'it', 'pt'].includes(languageCode) ? word.w.replace(ARTICLE, '') : word.w;
  const article = (word) => (word.w.match(ARTICLE)?.[0] ?? '').trim();

  function speak(s) {
    add('SPEAKING_PRACTICE', {
      ...inTarget,
      instruction: 'Say this sentence',
      prompt: s.t,
      promptTransliteration: s.r ?? null,
      ttsText: s.t,
      correctAnswer: s.t,
      promptGloss: glossOf(s),
      grammarNote: s.e || null,
      englishHint: s.e || null,
    });
  }
  function typeMeaning(word) {
    if (isEnglish) return chooseMeaning(word);
    add('FREE_TYPE_TRANSLATE', {
      instruction: 'Type the meaning in English',
      prompt: word.w,
      promptTransliteration: word.r ?? null,
      ttsText: word.y ?? word.w,
      correctAnswer: word.m,
      acceptedAnswers: meaningVariants(word),
      isCognate: comparable(word.w) === comparable(word.m),
      questionGuide: guideFor(word),
      grammarNote: usageNote(languageCode, word) || null,
    });
  }
  function explainGrammar() {
    add('MICRO_GRAMMAR_TIP', {
      instruction: grammar.new ? 'New grammar' : 'Grammar you know',
      prompt: grammar.t,
      correctAnswer: 'continue',
      ttsText: grammar.ex,
      microGrammarTitle: grammar.t,
      microGrammarBody: grammar.x,
      microGrammarExample: isEnglish ? grammar.ex : `${grammar.ex} — ${grammar.en}`,
    });
  }
  function readPassage(s) {
    const own = s.e.split(/(?<=[.!?])\s+/).filter((it) => it.length > 7);
    const foreign = shuffle(everySentence.map((it) => it.e)).filter(
      (it) => it.length > 7 && !s.e.includes(it),
    );
    const common = {
      passageTitle: 'A short text',
      passageGenre: 'READING',
      passageText: s.t,
      passageTransliteration: s.r ?? null,
      passageGloss: glossOf(s),
      ttsText: s.t,
      grammarNote: s.e || null,
    };
    if (isEnglish) {
      const word = chapter.neighbours.find((it) =>
        s.t
          .toLowerCase()
          .split(/[^a-z']+/)
          .includes(it.w),
      );
      if (!word) return false;
      add('READING_PASSAGE', {
        ...common,
        instruction: 'Read the text and answer',
        prompt: `What does “${word.w}” mean?`,
        correctAnswer: word.m,
        options: choices(
          word.m,
          meaningsLike(word).map((it) => it.m),
        ),
      });
      return true;
    }
    if (own.length === 0 || foreign.length < 2) return false;
    add('READING_PASSAGE', {
      ...common,
      instruction: 'Read the text and answer',
      prompt: 'What does the text say?',
      promptLanguage: 'en',
      correctAnswer: own[Math.floor(random() * own.length)],
      options: [],
    });
    const ex = exercises.at(-1);
    ex.options = choices(ex.correctAnswer, foreign, { count: 2, isClose: sameSentence });
    return true;
  }
  function tellStory(story) {
    const lines = story.lines;
    const speakers = { A: story.isNarrated ? 'Narrator' : 'Anna', B: story.isNarrated ? 'Voice' : 'Tom' };
    const dialogue = lines.map((line) => ({
      speaker: speakers[line.speaker],
      targetLine: line.text,
      englishLine: line.en,
    }));
    add('DIALOGUE_STORY', {
      instruction: `Story: ${story.title}`,
      prompt: story.question,
      promptLanguage: 'en',
      dialogue,
      passageTitle: story.title,
      correctAnswer: story.answer,
      options: shuffle([story.answer, ...story.wrong]),
      grammarNote: null,
    });
    if (isEnglish) return;
    for (const line of [lines[1], lines.at(-1)]) {
      const s = { t: line.text, e: line.en };
      add('MULTIPLE_CHOICE_CONTEXT', {
        instruction: 'What does this line from the story mean?',
        prompt: s.t,
        ttsText: s.t,
        correctAnswer: s.e,
        options: choices(s.e, shuffle(lines.map((it) => it.en)), { count: 2, isClose: sameSentence }),
        promptGloss: glossOf(s),
      });
    }
  }

  // ---------------------------------------------------------------- the lessons
  const reviewWords = chapter.rev.map(([w, m, r]) => ({ w, m, r, p: null, s: [] }));
  const spread = (list, count, step = 1) => list.filter((_, i) => i % step === 0).slice(0, count);
  /** Every word's n-th sentence, then the ones after it. */
  const nth = (list, n) => list.flatMap((word) => sentencesOf(word).slice(n, n + 1));

  const newWordLesson = (list, earlier) => {
    list.forEach((word, i) => {
      introduce(word);
      if (i === 1) chooseMeaning(list[0]);
      if (i === 2) chooseWord(list[1]);
    });
    matchPairs(list.length >= 4 ? list : [...list, ...words.filter((it) => !list.includes(it)).slice(0, 1)]);
    list.slice(2).forEach((word) => hearWord(word));
    chooseWord(list[0]);
    chooseMeaning(list.at(-1));
    earlier.slice(0, 2).forEach((word) => chooseMeaning(word));
    const [first] = nth(list, 0);
    if (first) chooseTranslation(first);
  };
  const sentenceLesson = (list) => {
    nth(list, 0).forEach((s) => buildEnglish(s));
    nth(list, 1).forEach((s) => buildTarget(s));
    nth(list, 2)
      .slice(0, 2)
      .forEach((s) => chooseTranslation(s));
    findMistake(list.flatMap(sentencesOf));
    const spoken = nth(list, 1)[0] ?? nth(list, 0)[0];
    if (spoken) hearAndBuild(spoken);
  };
  const shortFirst = (list) => [...list].sort((a, b) => a.t.length - b.t.length);
  const lessons = {
    1: () => newWordLesson(wordA, reviewWords.slice(0, 2)),
    2: () => sentenceLesson(wordA),
    3() {
      const list = chapter.gs;
      if (grammar) explainGrammar();
      list.slice(0, 3).forEach(fillGap);
      list.slice(0, 1).forEach(buildEnglish);
      list.slice(3, 5).forEach(buildTarget);
      list.slice(1, 2).forEach(chooseTranslation);
      list.slice(5, 6).forEach(fillGap);
      if (list.length < 5)
        nth(words, 0)
          .slice(0, 7 - list.length)
          .forEach(buildTarget);
    },
    4: () => newWordLesson(wordB, wordA),
    5: () => {
      sentenceLesson(wordB);
      if (chapter.stories?.[2]) tellStory(chapter.stories[2]);
    },
    6() {
      const list = shuffle(nth(words, 2).concat(nth(words, 1)));
      const short = shortFirst(list);
      hearWord(words[0]);
      list.slice(0, 3).forEach(hearSentence);
      list.slice(3, 6).forEach(hearAndBuild);
      if (chapter.gs[2]) fillGap(chapter.gs[2]);
      if (short[0]) hearAndType(short[0]);
      if (chapter.gs[4]) fillGap(chapter.gs[4]);
      hearWord(words.at(-1));
    },
    7() {
      if (chapter.story) tellStory(chapter.story);
      if (chapter.read) readPassage(chapter.read);
      const list = shuffle(nth(words, 2).concat(chapter.rs));
      list.slice(0, 3).forEach(chooseTranslation);
      list.slice(3, 5).forEach(buildEnglish);
      findMistake(shuffle(chapter.sents));
      matchPairs(shuffle(words));
      chooseMeaning(words[2]);
    },
    8() {
      const list = shortFirst(nth(words, 1).concat(nth(words, 0))).filter((s) => tokensOf(s).length >= 2);
      list.slice(0, 2).forEach(speak);
      list.slice(2, 4).forEach((s) => {
        buildTarget(s);
        speak(s);
      });
      list.slice(4, 6).forEach((s) => {
        hearSentence(s);
        speak(s);
      });
    },
    9() {
      if (chapter.stories?.[1]) tellStory(chapter.stories[1]);
      const known = reviewWords.length >= 3 ? reviewWords : [...reviewWords, ...words];
      matchPairs(known);
      known.slice(0, 2).forEach(chooseWord);
      chapter.rs.slice(0, 3).forEach(buildEnglish);
      chapter.rs.slice(3, 5).forEach(buildTarget);
      chapter.rs.slice(5, 7).forEach(hearAndBuild);
      known.slice(2, 5).forEach(chooseMeaning);
      if (chapter.rs.length < 4) nth(words, 1).slice(0, 4).forEach(buildEnglish);
    },
    10() {
      const list = shuffle(
        chapter.sents.map((s, i) => ({ ...s, word: words.find((it) => it.s.includes(i)) })),
      );
      shuffle(words).slice(0, 2).forEach(typeMeaning);
      list.slice(0, 3).forEach(buildTarget);
      if (chapter.gs[0]) fillGap(chapter.gs[0]);
      list.slice(3, 5).forEach(hearAndBuild);
      list.slice(5, 7).forEach(buildEnglish);
      findMistake(list);
      const spoken = shortFirst(list)[2];
      if (spoken) speak(spoken);
      matchPairs(shuffle(words));
    },
  };
  lessons[lessonNumber]();
  // Words of small languages can come without enough sentences; what is missing is made up with word practice.
  for (const word of shuffle(words)) {
    if (exercises.length >= 8) break;
    if (exercises.length % 2 === 0) chooseWord(word);
    else hearWord(word);
  }

  return lessonPayload({
    schemaVersion: CACHE_SCHEMA_VERSION,
    guidebook: chapterGuidebook(chapter, languageCode),
    exercises,
  });
}

function meaningVariants({ m, m2 }) {
  const all = [m, m2].filter(Boolean);
  return all.flatMap((it) => [it, it.replace(/^to /, ''), it.replace(/\s*\([^)]*\)/g, '')]).filter(Boolean);
}

export function chapterGuidebook(chapter, languageCode) {
  const { g: grammar, words, sents } = chapter;
  const rules = words.flatMap((word) => {
    const example = sents[word.s[0]];
    if (!example) return [];
    const explanation = usageNote(languageCode, word) || `It means “${word.m}”.`;
    return [
      {
        title: languageCode === 'en' ? word.w : `${word.w} · ${word.m}`,
        explanation,
        exampleTarget: example.t,
        exampleTransliteration: example.r ?? null,
        exampleEnglish: example.e,
      },
    ];
  });
  if (grammar) {
    rules.unshift({
      title: grammar.t,
      explanation: grammar.x,
      exampleTarget: grammar.ex,
      exampleTransliteration: null,
      exampleEnglish: grammar.en,
    });
  }
  return {
    summary:
      `${capitalize(words.map((it) => it.w).join(', '))}. ${grammar ? `Grammar: ${grammar.t}.` : ''}`.trim(),
    rules,
  };
}

/** The ten lesson rows of a chapter, as they are listed on the chapter screen. */
export const lessonRows = (chapter) =>
  LESSON_PLAN.map(({ title, archetype, topic }, i) => ({
    lessonNumber: i + 1,
    sectionNumber: i < 5 ? 1 : 2,
    title: archetype === 'READING' && chapter.story ? 'Story' : title,
    archetype,
    microTopic: topic(chapter),
  }));
