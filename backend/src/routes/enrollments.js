import { badRequest, conflict, notFound } from '../errors.js';
import { accountSnapshot, findEnrollment } from '../learners.js';
import { bodyParser, requireDifficulty, requireUuid } from '../requests.js';
import { text } from '../schemaTypes.js';

const parseExtension = bodyParser({ enrollmentId: text() });
const parseEnrollment = bodyParser({ languageCode: text(), difficulty: text() });

export function enrollmentRoutes(app, { db, course, session }) {
  /** Older versions of the app ask for more chapters at the end. The course is complete, so there are none. */
  app.post('/api/curriculum/extend', session, async (request) => {
    const enrollmentId = requireUuid(parseExtension(request).enrollmentId, 'Invalid enrollmentId');
    if (!(await findEnrollment(db, enrollmentId, request.userId))) throw notFound('Enrollment not found');
    throw conflict(
      'course_complete',
      'You have reached the end of this course. Repeat your favourite chapters or try another language!',
    );
  });

  app.post('/api/enrollments', session, async (request) => {
    const body = parseEnrollment(request);
    const difficulty = requireDifficulty(body.difficulty, 'Invalid difficulty level');
    const language = await db.one('SELECT id, code FROM languages WHERE code = $1', [
      body.languageCode.trim().toLowerCase(),
    ]);
    if (!language) throw badRequest('invalid_language', 'Language not supported');
    await db.tx((q) => course.activateLanguage(q, request.userId, language, difficulty));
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
