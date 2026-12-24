/**
 * Packs the compiled chapters (one JSON file per language) into what the server reads:
 * course/<code>.bin, blocks of ten chapters gzipped one by one, plus index.json and stories.json.
 * usage: node course-src/tools/pack.js <folder with the compiled files>
 */
import { existsSync, readFileSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { gzipSync } from 'node:zlib';
import { kindOf, tidyPartners, writeFirstChapters } from './firstChapters.js';

const source = process.argv[2];
const out = new URL('../../course/', import.meta.url);
const CODES = ['en', 'de', 'es', 'fr', 'it', 'pt', 'ja', 'zh', 'ko', 'ur'];
/** Words a learner of each level is expected to know already; it says where on the ladder they start. */
const LEVELS = {
  beginner: { knownWords: 0, latest: 0 },
  intermediate: { knownWords: 700, latest: 0.2 },
  advanced: { knownWords: 1700, latest: 0.4 },
  fluent: { knownWords: 2700, latest: 0.55 },
};

const stories = [];
for (const line of readFileSync(new URL('../stories.txt', import.meta.url), 'utf8').split(/\r?\n/)) {
  if (line.startsWith('## ')) {
    const [cefr, title, question, answer, wrong1, wrong2] = line.slice(3).split(' | ');
    stories.push({ cefr, title, question, answer, wrong: [wrong1, wrong2], lines: [] });
  } else if (/^[AB] \| /.test(line)) {
    const [speaker, ...cells] = line.split(' | ');
    stories.at(-1).lines.push({ speaker, ...Object.fromEntries(cells.map((it) => [it.slice(0, 2), it.slice(4).trim()])) });
  }
}
for (const story of stories) story.isNarrated = story.lines.filter((it) => it.speaker === 'A').length > story.lines.length - 2;

/** Every story comes twice: at its level, and once more much later, when it is easy to follow by ear. */
function placeStories(chapters) {
  const at = new Map();
  const place = (story, wanted) => {
    let i = Math.max(3, Math.round(wanted));
    while (i < chapters.length && (at.has(i) || at.has(i - 1))) i++;
    if (i < chapters.length) at.set(i, story);
  };
  const levels = ['A1', 'A2', 'B1', 'B2'];
  const last = Math.min(chapters.length, 500);
  const edge = [0, 0.125, 0.31, 0.64, 0.98].map((it) => it * last);
  levels.forEach((level, n) => {
    const own = stories.flatMap((it, i) => (it.cefr === level ? [i] : []));
    own.forEach((story, k) => place(story, edge[n] + ((k + 0.6) / own.length) * (edge[n + 1] - edge[n])));
  });
  if (chapters.length > 150) stories.forEach((_, i) => place(i, 45 + ((i + 0.4) / stories.length) * (chapters.length - 60)));
  return at;
}

const short = (meaning) => meaning.replace(/^to /, '').replace(/\s*\([^)]*\)/g, '');
const capital = (text) => text.charAt(0).toUpperCase() + text.slice(1);

/** The English course explains its first words in simple English instead of translating them. */
const englishMeanings = new Map(
  readFileSync(new URL('../core-words-en.txt', import.meta.url), 'utf8')
    .split(/\r?\n/)
    .filter((it) => it.includes(' = '))
    .map((it) => it.split(' = ')),
);
function explainInEnglish(blocks) {
  const plain = (w, m) => m === w || m === `to ${w}`;
  for (const { chapters, gloss } of blocks) {
    for (const { words, rev } of chapters) {
      for (const word of words) if (plain(word.w, word.m)) word.m = englishMeanings.get(word.m) ?? word.m;
      for (const row of rev) if (plain(row[0], row[1])) row[1] = englishMeanings.get(row[1]) ?? row[1];
    }
    for (const row of Object.values(gloss)) row[0] = englishMeanings.get(row[0]) ?? englishMeanings.get(`to ${row[0]}`) ?? row[0];
  }
}

const languages = {};
for (const code of CODES) {
  const file = join(source, `${code}.json`);
  if (!existsSync(file)) {
    console.warn(`no course for ${code}`);
    continue;
  }
  const blocks = JSON.parse(readFileSync(file, 'utf8').replace(/([A-Za-z])۔\./g, '$1.'));
  const chapters = blocks.flatMap((it) => it.chapters);
  writeFirstChapters(code, blocks, (word) => (code === 'en' ? word.w : word.m));
  if (code === 'en') explainInEnglish(blocks);
  for (const { words } of chapters) for (const word of words) word.p = kindOf(word);
  for (const { chapters: own } of blocks) for (const { neighbours = [] } of own) for (const it of neighbours) it.p = kindOf(it);
  tidyPartners(code, chapters);
  const storyAt = placeStories(chapters);
  const seen = new Map();
  const rows = chapters.map((chapter, i) => {
    if (storyAt.has(i)) chapter.story = storyAt.get(i);
    // A word can have lost its sentences on the way; it is still taught, from its card.
    for (const word of chapter.words) if (!word.m2) delete word.m2;
    const names = chapter.words.map((it) => (code === 'en' ? it.w : short(it.m))).filter((it) => it.length <= 16);
    let title = chapter.topic ?? names.slice(0, 2).map((it, n) => (n === 0 ? capital(it) : it)).join(' & ');
    if (!title) title = capital(short(chapter.words[0].m)).slice(0, 40);
    seen.set(title, (seen.get(title) ?? 0) + 1);
    if (seen.get(title) > 1) title = `${title} ${seen.get(title)}`;
    const description = `${chapter.words.slice(0, 4).map((it) => it.w).join(', ')} … · ${chapter.g?.t ?? 'Sentences'}`;
    return [title, description, chapter.cefr, chapter.g?.new ? 1 : 0];
  });
  const packed = blocks.map((it) => gzipSync(JSON.stringify(it), { level: 9 }));
  const offsets = packed.reduce((list, it) => [...list, list.at(-1) + it.length], [0]);
  writeFileSync(new URL(`${code}.bin`, out), Buffer.concat(packed));

  // A level starts where its known words end, but leaves a fair part of the ladder ahead in small languages.
  const perChapter = chapters[0].words.length;
  const starts = Object.fromEntries(
    Object.entries(LEVELS).map(([level, { knownWords, latest }]) => [
      level,
      Math.round(Math.min(knownWords / perChapter, chapters.length * latest)),
    ]),
  );
  languages[code] = { starts, offsets, chapters: rows };
  console.log(code, chapters.length, 'chapters', JSON.stringify(starts), `${Math.round(offsets.at(-1) / 1024)} KB`, storyAt.size, 'stories');
}
writeFileSync(new URL('stories.json', out), JSON.stringify(stories));
writeFileSync(
  new URL('index.json', out),
  JSON.stringify({
    credits: [
      { name: 'Tatoeba', url: 'https://tatoeba.org', license: 'CC BY 2.0 FR', use: 'Example sentences and translations' },
      { name: 'Wiktionary', url: 'https://www.wiktionary.org', license: 'CC BY-SA 4.0', use: 'Word meanings and forms, through kaikki.org' },
    ],
    languages,
  }),
);
