/** Puts the hand-written material (first-sentences.txt, first-notes.txt) into the compiled chapters. */
import { readFileSync } from 'node:fs';

const LANGUAGES = ['en', 'de', 'es', 'fr', 'it', 'pt', 'ja', 'zh'];
const FIRST_CHAPTERS = 3;
/** The first grammar point of every language is "to be"; the wrong options come from the same list. */
const TO_BE = {
  en: ['am', 'is', 'are'],
  de: ['bin', 'bist', 'ist', 'sind'],
  es: ['soy', 'eres', 'es', 'somos', 'son'],
  fr: ['suis', 'es', 'est', 'sommes', 'sont'],
  it: ['sono', 'sei', 'è', 'siamo'],
  pt: ['sou', 'é', 'somos', 'são'],
  ja: ['です', 'ます', 'から', 'まで'],
  zh: ['是', '有', '做', '去'],
};

const read = (name) => readFileSync(new URL(`../${name}`, import.meta.url), 'utf8').split(/\r?\n/);

const sentences = new Map();
const glosses = {};
let section = null;
for (const line of read('first-sentences.txt')) {
  if (line.startsWith('## words ')) {
    section = { words: line.slice(9).trim() };
    glosses[section.words] = [];
  } else if (line.startsWith('## ')) {
    section = { list: [] };
    sentences.set(line.slice(3).trim(), section.list);
  } else if (section?.words && line) {
    glosses[section.words].push(...line.split('; ').map((it) => it.split('=').map((part) => part.trim())));
  } else if (section?.list && line) {
    section.list.push(Object.fromEntries(line.split(' | ').map((it, i) => [LANGUAGES[i], it === '-' ? null : it])));
  }
}
const notes = new Map(read('first-notes.txt').filter((it) => it.includes(' = ')).map((it) => it.split(' = ')));

const PUNCTUATION = /^[、。，！？：；]$/;
const capital = (text) => text.charAt(0).toUpperCase() + text.slice(1);

function toSentence(code, row) {
  if (code === 'en') return { t: row.en, e: '' };
  if (code !== 'ja' && code !== 'zh') return { t: row[code], e: row.en };
  const k = row[code].split(' ');
  const romanized = new Map(glosses[code].map(([word, , roman]) => [word, roman]));
  const WESTERN = { '、': ',', '。': '.', '，': ',', '！': '!', '？': '?' };
  let r = '';
  for (const token of k) {
    if (PUNCTUATION.test(token)) r += WESTERN[token];
    else if (romanized.has(token)) r += `${r ? ' ' : ''}${romanized.get(token)}`;
    else throw new Error(`No reading for '${token}' in first-sentences.txt`);
  }
  return { t: k.join(''), e: row.en, k, r: capital(r) };
}

function gapSentences(code, pool) {
  const forms = TO_BE[code];
  const found = pool.flatMap((s) => {
    const pattern = code === 'ja' || code === 'zh' ? forms[0] : `(?<![\\p{L}'’])(?:${forms.join('|')})(?![\\p{L}'’])`;
    const hits = [...s.t.matchAll(new RegExp(pattern, 'giu'))];
    if (hits.length !== 1) return [];
    const [{ 0: form, index }] = hits;
    const isCapital = form !== form.toLowerCase();
    const x = forms.filter((it) => it !== form.toLowerCase()).map((it) => (isCapital ? capital(it) : it));
    return [{ ...s, h: [index, index + form.length], x, form: form.toLowerCase() }];
  });
  // The forms take turns, so that not all sentences practise the same one.
  const groups = Map.groupBy(found, (it) => it.form);
  const mixed = [];
  for (let i = 0; mixed.length < found.length; i++) for (const group of groups.values()) if (group[i]) mixed.push(group[i]);
  return mixed.slice(0, 6).map(({ form, ...s }) => s);
}

/** `keyOf(word)` gives the English core word that a taught word stands for. */
export function writeFirstChapters(code, blocks, keyOf) {
  const chapters = blocks.flatMap((it) => it.chapters);
  for (const chapter of chapters.slice(0, 5)) {
    for (const word of chapter.words) {
      const key = keyOf(word);
      if (!notes.has(key)) continue;
      word.n = notes.get(key);
      delete word.f;
      word.p = /^(I|you|he|she)$/.test(key) ? 'PRON' : key === 'good' ? word.p : 'INTJ';
    }
  }
  if (!LANGUAGES.includes(code)) return;

  const taught = chapters.slice(0, 5).flatMap((it) => it.words);
  glosses[code]?.unshift(...taught.filter((it) => it.r).map((it) => [it.w, it.m, it.r]));

  const replaced = new Map();
  const rowOf = new Map();
  let count = 0;
  for (const chapter of chapters.slice(0, 5)) {
    for (const word of chapter.words) {
      const list = sentences.get(keyOf(word))?.filter((it) => it[code]);
      if (!list || rowOf.has(keyOf(word))) continue;
      rowOf.set(keyOf(word), true);
      const own = list.slice(0, 3).map((it) => toSentence(code, it));
      word.s = own.map((sentence, i) => {
        const index = word.s[i] ?? chapter.sents.length;
        if (chapter.sents[index]) replaced.set(chapter.sents[index].t, sentence);
        chapter.sents[index] = sentence;
        count++;
        return index;
      });
    }
  }
  for (const chapter of chapters) chapter.rs = chapter.rs.map((it) => replaced.get(it.t) ?? it);

  const pool = [];
  for (const chapter of chapters.slice(0, FIRST_CHAPTERS)) {
    const own = gapSentences(code, chapter.words.flatMap((it) => it.s.map((i) => chapter.sents[i])));
    const used = new Set(own.map((it) => it.t));
    chapter.gs = [...own, ...gapSentences(code, pool).filter((it) => !used.has(it.t))].slice(0, 6);
    pool.unshift(...chapter.words.flatMap((it) => it.s.map((i) => chapter.sents[i])));
  }

  const { gloss } = blocks[0];
  for (const [word, meaning, roman] of glosses[code] ?? []) {
    if (gloss[word.toLowerCase()] && !roman) continue;
    gloss[word.toLowerCase()] = [meaning, '', ...(roman ? [roman] : [])];
  }
  const missing = new Set();
  for (const chapter of chapters.slice(0, FIRST_CHAPTERS)) {
    for (const s of chapter.sents) {
      for (const token of s.k ?? s.t.split(/\s+/)) {
        const word = token.replace(/^[¡¿]+|[\s.,!?、。，！？]+$/g, '').toLowerCase();
        if (word && !gloss[word]) missing.add(word);
      }
    }
  }
  if (missing.size > 0) console.warn(code, 'words without a meaning:', [...missing].join(' '));
  return count;
}

const PRONOUNS = new Set(['it', 'we', 'they', 'this', 'that', 'who', 'what', 'where', 'when', 'how', 'why', 'which', 'how much']);
const NUMBERS = new Set('one two three four five six seven eight nine ten hundred thousand'.split(' '));
const ADJECTIVES = new Set(
  'tired hungry thirsty sick afraid big small new old hot cold expensive cheap happy sad beautiful good bad long short fast slow easy difficult young tall heavy light open closed left right early late white black red blue green'.split(' '),
);

/** Words whose kind the dictionary did not tell get it from their meaning. */
export function kindOf({ p, m }) {
  if (p !== 'WORD') return p;
  if (m.startsWith('to ')) return 'VERB';
  if (NUMBERS.has(m)) return 'NUM';
  if (PRONOUNS.has(m)) return 'PRON';
  if (ADJECTIVES.has(m)) return 'ADJ';
  if (/^(very|not|yesterday|today|tomorrow|now|always|never|here|there|often|also)$/.test(m)) return 'ADV';
  if (m === 'because') return 'CONJ';
  return 'NOUN';
}

/** Partners that are true but have no place in the first weeks, and some that the dictionary translated oddly. */
const GLOOMY = /^(to )?(die|pass away|kill|rob|abandon|smoke|disappoint|lose|suffer|steal|murder|dead|blind|deceive|be wrong)$/;
const BETTER = { es: { menor: 'younger', mayor: 'older', numeroso: 'large' }, fr: { tromper: 'to deceive', emmener: 'to take along' }, pt: { novo: 'young, new', costumar: 'usually do' } };
export function tidyPartners(code, chapters) {
  chapters.forEach(({ words }, i) => {
    for (const word of words) {
      if (!word.c) continue;
      word.c = word.c
        .map(([w, m, ...rest]) => [w, BETTER[code]?.[w] ?? m, ...rest])
        .filter(([, m]) => i >= 40 || !GLOOMY.test(m));
      if (word.c.length === 0) delete word.c;
    }
  });
}
