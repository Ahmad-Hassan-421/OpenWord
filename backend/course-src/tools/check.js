/** Builds every lesson of the packed course and checks it. usage: node course-src/tools/check.js [codes] [every n-th chapter] */
import { openCourseLibrary } from '../../src/course/library.js';
import { buildLesson } from '../../src/course/lessonBuilder.js';
import { LESSONS_PER_CHAPTER } from '../../src/models.js';
import { lessonErrors } from '../../src/course/exerciseValidator.js';
import { SUPPORTED_LANGUAGES } from '../../src/languages.js';

const codes = (process.argv[2] ?? '').split(',').filter(Boolean);
const step = Number(process.argv[3] ?? 1);
const library = await openCourseLibrary();
let failed = 0;
for (const { code, name } of SUPPORTED_LANGUAGES) {
  if (codes.length > 0 && !codes.includes(code)) continue;
  if (!library.languages.includes(code)) { console.log(code, 'no course'); continue; }
  const kinds = new Map(), types = new Map();
  let lessons = 0, exercises = 0, bad = 0;
  for (let n = 1; n <= library.size(code); n += step) {
    const chapter = await library.chapter(code, n);
    for (let l = 1; l <= LESSONS_PER_CHAPTER; l++) {
      const lesson = buildLesson(chapter, { languageCode: code, languageName: name }, l);
      lessons++; exercises += lesson.exercises.length;
      for (const ex of lesson.exercises) types.set(ex.type, (types.get(ex.type) ?? 0) + 1);
      const errors = lessonErrors(lesson, code);
      if (lesson.exercises.length < 8) errors.push('short lesson');
      if (errors.length) bad++;
      for (const error of errors) {
        const kind = `L${l} ${String(error).replace(/^.*?(?:exercise|Exercise) \d+/, '').replace(/['"“].*?['"”]/g, '…').slice(0, 90)}`;
        if (!kinds.has(kind)) kinds.set(kind, { count: 0, first: `ch${n}: ${String(error).slice(0, 220)}` });
        kinds.get(kind).count++;
      }
    }
  }
  failed += bad;
  console.log(`${code}: ${lessons} lessons, ${(exercises / lessons).toFixed(1)} exercises each, ${bad} with errors`);
  console.log('  ', [...types].map(([k, v]) => `${k} ${v}`).join(', '));
  for (const [kind, { count, first }] of [...kinds].sort((a, b) => b[1].count - a[1].count).slice(0, 12)) console.log('  ', count, kind, '|', first);
}
await library.close?.();
process.exit(failed ? 1 : 0);
