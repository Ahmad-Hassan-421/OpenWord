import { open, readFile } from 'node:fs/promises';
import { promisify } from 'node:util';
import { gunzip } from 'node:zlib';

/**
 * The stored course. Each language is one long ladder of chapters in `course/<code>.bin`: blocks of ten
 * chapters, each packed on its own, so that a lesson only ever reads one or two small parts of the file.
 * `course/index.json` says where the blocks are and holds the title of every chapter.
 */
const COURSE_DIR = new URL('../../course/', import.meta.url);
const BLOCK_SIZE = 10;
const MAX_CACHED_BLOCKS = 60;
const unpack = promisify(gunzip);

/** Chapters that one difficulty level offers: a window on the ladder of the language. */
export const CHAPTERS_PER_LEVEL = 500;

export async function openCourseLibrary() {
  const index = JSON.parse(await readFile(new URL('index.json', COURSE_DIR), 'utf8'));
  const stories = JSON.parse(await readFile(new URL('stories.json', COURSE_DIR), 'utf8'));
  const files = new Map();
  /** Least recently used blocks are dropped first. */
  const blocks = new Map();

  function requireLanguage(code) {
    const language = index.languages[code];
    if (!language) throw new Error(`There is no stored course for language '${code}'`);
    return language;
  }

  /** First position on the ladder and number of chapters of a level. */
  function levelOf(code, difficulty) {
    const { starts, chapters } = requireLanguage(code);
    return {
      start: starts[difficulty.toLowerCase()] ?? 0,
      count: Math.min(CHAPTERS_PER_LEVEL, chapters.length),
    };
  }

  /**
   * Place on the ladder of a level's n-th chapter. A level goes up from its start to the top of the ladder;
   * when that is less than a full level, it ends with the chapters just below its start.
   */
  function positionOf(code, { start, count }, chapterNumber) {
    const total = requireLanguage(code).chapters.length;
    const ahead = Math.min(count, total - start);
    return chapterNumber <= ahead ? start + chapterNumber - 1 : total - count + (chapterNumber - ahead) - 1;
  }

  async function readBlock(code, blockNumber) {
    const { offsets } = requireLanguage(code);
    if (!files.has(code)) files.set(code, open(new URL(`${code}.bin`, COURSE_DIR), 'r'));
    const file = await files.get(code);
    const position = offsets[blockNumber];
    const { buffer } = await file.read({
      buffer: Buffer.alloc(offsets[blockNumber + 1] - position),
      position,
    });
    return JSON.parse((await unpack(buffer)).toString('utf8'));
  }

  function loadBlock(code, blockNumber) {
    const key = `${code}:${blockNumber}`;
    const cached = blocks.get(key) ?? readBlock(code, blockNumber);
    blocks.delete(key);
    blocks.set(key, cached);
    cached.catch(() => blocks.delete(key));
    if (blocks.size > MAX_CACHED_BLOCKS) blocks.delete(blocks.keys().next().value);
    return cached;
  }

  return {
    credits: index.credits,
    languages: Object.keys(index.languages),
    levelOf,

    /** Titles and descriptions of a level, numbered from 1 as the learner sees them. */
    outline(code, difficulty) {
      const level = levelOf(code, difficulty);
      const { chapters } = requireLanguage(code);
      return Array.from({ length: level.count }, (_, i) => {
        const position = positionOf(code, level, i + 1);
        const [title, description, cefrLevel, isGrammar] = chapters[position];
        return {
          chapterNumber: i + 1,
          ladderNumber: position + 1,
          title,
          description,
          cefrLevel,
          chapterType: isGrammar ? 'grammar' : 'standard',
          difficultyTier: difficulty.toLowerCase(),
          targetWordCountRange:
            cefrLevel === 'A1' ? '3-6 words' : cefrLevel === 'A2' ? '5-9 words' : '7-14 words',
        };
      });
    },

    /** Number of stored chapters of a language. */
    size: (code) => requireLanguage(code).chapters.length,

    /** Everything a lesson is built from. Chapters are numbered from 1 along the ladder of the language. */
    async chapter(code, ladderNumber) {
      const position = ladderNumber - 1;
      if (!requireLanguage(code).chapters[position])
        throw new Error(`No chapter ${ladderNumber} in '${code}'`);
      const block = await loadBlock(code, Math.floor(position / BLOCK_SIZE));
      const chapter = block.chapters[position % BLOCK_SIZE];
      const primaryIndex = chapter.story == null ? (ladderNumber - 1) % stories.length : chapter.story;
      // Assign 2 to 3 distinct stories per chapter across all languages (Item 10).
      const storyCount = ladderNumber % 3 === 0 ? 3 : 2;
      const chapterStories = [];
      const seen = new Set();
      let cursor = primaryIndex;
      while (chapterStories.length < Math.min(storyCount, stories.length)) {
        const idx = ((cursor % stories.length) + stories.length) % stories.length;
        if (!seen.has(idx)) {
          seen.add(idx);
          const item = stories[idx];
          chapterStories.push({ ...item, lines: item.lines.map((line) => ({ ...line, text: line[code] })) });
        }
        cursor += 7;
      }
      const primaryStory = chapterStories[0] ?? null;
      return {
        ...chapter,
        ladderNumber,
        title: requireLanguage(code).chapters[position][0],
        gloss: block.gloss,
        /** Words of the neighbouring chapters, for wrong options of the same kind. */
        neighbours: block.chapters.flatMap((it) => it.words),
        story: primaryStory,
        stories: chapterStories,
      };
    },

    async close() {
      for (const file of files.values()) await (await file).close();
      files.clear();
    },
  };
}
