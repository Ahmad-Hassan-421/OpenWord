import { activateLanguage, insertChapters } from '../curriculum/store.js';
import { badRequest, conflict, notFound } from '../errors.js';
import { accountSnapshot, findEnrollment } from '../learners.js';
import { bodyParser, requireDifficulty, requireUuid } from '../requests.js';
import { text } from '../schemaTypes.js';

const EXTENSION_SIZE = 100;

const parseExtension = bodyParser({ enrollmentId: text() });
const parseEnrollment = bodyParser({ languageCode: text(), difficulty: text() });

export function enrollmentRoutes(app, { db, lessons, session }) {
  app.post('/api/curriculum/extend', session, async (request) => {
    const { userId } = request;
    const enrollmentId = requireUuid(parseExtension(request).enrollmentId, 'Invalid enrollmentId');
    const [enrollment, recent] = await Promise.all([
      findEnrollment(db, enrollmentId, userId),
      db.query('SELECT title FROM chapters WHERE enrollment_id = $1 ORDER BY chapter_number DESC LIMIT 10', [
        enrollmentId,
      ]),
    ]);
    if (!enrollment) throw notFound('Enrollment not found');

    const unlocked = enrollment.total_chapters_unlocked;
    const startChapter = unlocked + 1;
    const endChapter = unlocked + EXTENSION_SIZE;
    const chapters = await lessons.planExtension({
      languageName: enrollment.language_name,
      difficulty: enrollment.difficulty,
      startChapter,
      endChapter,
      recentTopics: recent.map((it) => it.title),
    });

    await db.tx(async (q) => {
      const [extended] = await q(
        `UPDATE user_language_enrollments SET total_chapters_unlocked = $3, current_chapter_number = $4,
           current_lesson_number = 1
         WHERE id = $1 AND total_chapters_unlocked = $2 RETURNING id`,
        [enrollmentId, unlocked, endChapter, startChapter],
      );
      if (!extended) throw conflict('already_extended', 'These levels were just added. Please refresh.');
      await insertChapters(q, { enrollmentId, languageId: enrollment.language_id }, chapters);
    });
    return {
      newTotalChaptersUnlocked: endChapter,
      addedFrom: startChapter,
      addedTo: endChapter,
      activeEnrollment: (await accountSnapshot(db, userId)).activeEnrollment,
    };
  });

  app.post('/api/enrollments', session, async (request) => {
    const body = parseEnrollment(request);
    const difficulty = requireDifficulty(body.difficulty, 'Invalid difficulty level');
    const language = await db.one('SELECT id, name FROM languages WHERE code = $1', [
      body.languageCode.trim().toLowerCase(),
    ]);
    if (!language) throw badRequest('invalid_language', 'Language not supported');
    await db.tx((q) => activateLanguage(q, request.userId, language, difficulty));
    return accountSnapshot(db, request.userId);
  });

  app.post('/api/enrollments/:enrollmentId/activate', session, async (request) => {
    const enrollmentId = requireUuid(request.params.enrollmentId, 'Invalid enrollmentId');
    if (!(await findEnrollment(db, enrollmentId, request.userId))) throw notFound('Enrollment not found');
    await db.query('UPDATE user_language_enrollments SET is_active = (id = $2) WHERE user_id = $1', [
      request.userId,
      enrollmentId,
    ]);
    return accountSnapshot(db, request.userId);
  });
}
