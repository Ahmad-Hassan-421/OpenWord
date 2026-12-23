import assert from 'node:assert/strict';
import { mkdtemp, rm } from 'node:fs/promises';
import { createServer } from 'node:http';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { after, before, test } from 'node:test';
import EmbeddedPostgres from 'embedded-postgres';
import pg from 'pg';
import { buildApp } from '../src/app.js';
import { loadConfig } from '../src/config.js';
import { todayIn } from '../src/services/streak.js';
import { germanLesson } from './fixtures.js';

const PASSWORD = 'OpenWord2026!';
const ADMIN_EMAIL = 'admin@openword.test';

let postgres;
let dataDir;
let sql;
let gemini;
let app;

const freePort = () =>
  new Promise((resolve) => {
    const server = createServer().listen(0, '127.0.0.1', () => {
      const { port } = server.address();
      server.close(() => resolve(port));
    });
  });

/** Stands in for the Gemini API. Set `answer` to a function of the prompt that returns [status, value]. */
async function startGemini() {
  const fake = { calls: 0, answer: () => [503, null] };
  const server = createServer(async (request, response) => {
    const chunks = [];
    for await (const chunk of request) chunks.push(chunk);
    fake.calls += 1;
    const [status, value] = fake.answer(JSON.parse(Buffer.concat(chunks)).contents[0].parts[0].text);
    response.writeHead(status, { 'Content-Type': 'application/json' });
    response.end(
      JSON.stringify({
        candidates: [{ content: { parts: [{ text: `\`\`\`json\n${JSON.stringify(value)}\n\`\`\`` }] } }],
      }),
    );
  });
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  fake.url = `http://127.0.0.1:${server.address().port}`;
  fake.close = () => new Promise((resolve) => server.close(resolve));
  return fake;
}

async function api(method, url, { token, body, headers } = {}) {
  const response = await app.inject({
    method,
    url,
    headers: { ...(token && { authorization: `Bearer ${token}` }), ...headers },
    ...(body && { payload: body }),
  });
  return { status: response.statusCode, body: response.body ? response.json() : null };
}

async function signUp(email) {
  const { status, body } = await api('POST', '/api/auth/signup', {
    headers: { 'x-forwarded-for': email },
    body: { email, password: PASSWORD, privacyPolicyAccepted: true, timezone: 'Asia/Karachi' },
  });
  assert.equal(status, 201);
  return { token: body.token, user: body.user };
}

async function onboard(name, languageCode = 'de') {
  const account = await signUp(`${name}@openword.test`);
  const { status, body } = await api('POST', '/api/onboarding/complete', {
    token: account.token,
    body: { displayName: name, username: name, languageCode, difficulty: 'beginner' },
  });
  assert.equal(status, 200, JSON.stringify(body));
  return { ...account, enrollment: body.activeEnrollment };
}

const isUnitPrompt = (prompt) => prompt.includes('designing a cohesive 10-chapter curriculum unit');
const query = async (text, params) => (await sql.query(text, params)).rows;

before(async () => {
  dataDir = await mkdtemp(join(tmpdir(), 'openword-test-'));
  const port = await freePort();
  postgres = new EmbeddedPostgres({
    databaseDir: join(dataDir, 'db'),
    user: 'postgres',
    password: 'postgres',
    port,
    persistent: false,
    initdbFlags: ['--encoding=UTF8', '--locale=C'],
    onLog: () => {},
    onError: () => {},
  });
  await postgres.initialise();
  await postgres.start();

  const databaseUrl = `postgres://postgres:postgres@127.0.0.1:${port}/postgres?sslmode=disable`;
  sql = new pg.Client({ connectionString: databaseUrl.split('?')[0] });
  await sql.connect();
  gemini = await startGemini();
  app = await buildApp(
    loadConfig({
      readDotEnv: false,
      env: {
        APP_ENV: 'test',
        DATABASE_URL: databaseUrl,
        JWT_SECRET: 'test-jwt-secret',
        CRON_SECRET: 'test-cron-secret',
        ADMIN_EMAIL,
        GEMINI_API_KEY: 'test-key',
        GEMINI_BASE_URL: gemini.url,
      },
    }),
  );
});

after(async () => {
  await app?.close();
  await sql?.end();
  await gemini?.close();
  await postgres?.stop();
  await rm(dataDir, { recursive: true, force: true, maxRetries: 5 }).catch(() => {});
});

test('health reports a working database', async () => {
  const { status, body } = await api('GET', '/health');
  assert.equal(status, 200);
  assert.equal(body.status, 'ok');
  assert.equal(body.supportedLanguagesCount, 10);
  assert.equal((await api('HEAD', '/health')).status, 200);
  assert.equal((await api('HEAD', '/')).status, 200);
  assert.equal((await api('GET', '/api/languages')).body.length, 10);
});

test('starting twice changes nothing', async () => {
  const { Database } = await import('../src/db.js');
  const { host, port } = sql;
  const second = new Database({
    databaseUrl: `postgres://postgres:postgres@${host}:${port}/postgres?sslmode=disable`,
  });
  const before = await query('SELECT id, code FROM languages ORDER BY code');
  assert.equal(await second.init(), true);
  await second.close();
  assert.deepEqual(await query('SELECT id, code FROM languages ORDER BY code'), before);
});

test('removed endpoints are gone', async () => {
  assert.equal((await api('GET', '/api/mistakes')).status, 404);
  assert.equal((await api('GET', '/api/profile/export-data')).status, 404);
});

test('an account can be created, used and signed in to', async () => {
  const { token, user } = await signUp('Casey@OpenWord.test');
  assert.equal(user.email, 'casey@openword.test');
  assert.equal(user.displayName, 'Casey');
  assert.equal(user.role, 'user');
  assert.equal(user.timezone, 'Asia/Karachi');
  assert.match(user.privacyPolicyAcceptedAt, /^\d{4}-\d\d-\d\dT.*Z$/);

  const me = await api('GET', '/api/auth/me', { token });
  assert.equal(me.status, 200);
  assert.equal(me.body.token, '');
  assert.equal(me.body.activeEnrollment, null);
  assert.equal((await api('GET', '/api/auth/me')).status, 401);
  assert.equal((await api('GET', '/api/auth/me', { token: `${token}x` })).status, 401);

  const again = await api('POST', '/api/auth/signup', {
    body: { email: 'casey@openword.test', password: PASSWORD, privacyPolicyAccepted: true },
  });
  assert.equal(again.status, 409);
  assert.equal(again.body.error, 'email_exists');

  const login = (password) =>
    api('POST', '/api/auth/login', { body: { email: 'casey@openword.test', password } });
  assert.equal((await login(PASSWORD)).status, 200);
  assert.equal((await login('Wrong2026!')).status, 401);
  const incomplete = await api('POST', '/api/auth/login', { body: { email: 'casey@openword.test' } });
  assert.equal(incomplete.status, 400);
});

test('simultaneous sign-ups for one address create one account', async () => {
  const attempt = () =>
    api('POST', '/api/auth/signup', {
      body: { email: 'race@openword.test', password: PASSWORD, privacyPolicyAccepted: true },
    });
  const statuses = (await Promise.all([attempt(), attempt(), attempt()])).map((it) => it.status);
  assert.deepEqual(statuses.sort(), [201, 409, 409]);
});

test('a password can be reset once with a code', async () => {
  const bcrypt = (await import('bcryptjs')).default;
  const { user } = await signUp('forgetful@openword.test');
  const email = user.email;
  await api('POST', '/api/auth/forgot-password/request-otp', { body: { email } });
  await query('UPDATE password_reset_otps SET otp_hash = $1 WHERE user_id = $2', [
    await bcrypt.hash('123456', 4),
    user.id,
  ]);

  const verify = (otp) => api('POST', '/api/auth/forgot-password/verify-otp', { body: { email, otp } });
  const wrong = await verify('000000');
  assert.equal(wrong.status, 401);
  assert.match(wrong.body.message, /4 attempt\(s\) remaining/);
  const { body } = await verify('123456');
  assert.equal(body.verified, true);

  const newPassword = 'Changed2026!';
  const reset = () =>
    api('POST', '/api/auth/forgot-password/reset', { body: { resetToken: body.resetToken, newPassword } });
  assert.equal((await reset()).status, 200);
  assert.equal((await reset()).status, 400);
  const login = await api('POST', '/api/auth/login', { body: { email, password: newPassword } });
  assert.equal(login.status, 200);
});

test('onboarding creates 500 levels and checks usernames', async () => {
  const { token, enrollment } = await onboard('planner');
  assert.equal(enrollment.languageCode, 'de');
  assert.equal(enrollment.totalChaptersUnlocked, 500);

  const base = `/api/curriculum/${enrollment.id}/chapters`;
  const last = (await api('GET', `${base}?page=50&pageSize=10`, { token })).body;
  assert.equal(last.chapters.length, 10);
  assert.equal(last.chapters.at(-1).chapterNumber, 500);
  assert.equal(last.hasMore, false);
  const first = (await api('GET', `${base}?limit=3`, { token })).body;
  assert.deepEqual(
    first.chapters.map((it) => it.isUnlocked),
    [true, false, false],
  );

  const check = (name) => api('GET', `/api/auth/check-username?username=${name}`);
  assert.equal((await check('Planner')).body.available, false);
  assert.equal((await check('someone_new')).body.available, true);

  const stranger = await signUp('stranger@openword.test');
  assert.equal((await api('GET', base, { token: stranger.token })).status, 404);
  assert.equal((await api('GET', '/api/curriculum/nope/chapters', { token })).status, 400);
});

test('lessons are written once, reused, and completed', async () => {
  let lessonsWritten = 0;
  gemini.calls = 0;
  gemini.answer = (prompt) => {
    if (isUnitPrompt(prompt)) return [404, null];
    lessonsWritten += 1;
    return [200, germanLesson(`topic${lessonsWritten}`)];
  };
  const { token, enrollment } = await onboard('student');

  const chapter = (await api('GET', `/api/curriculum/${enrollment.id}/chapters/1`, { token })).body;
  assert.equal(chapter.lessons.length, 15);
  assert.equal(chapter.lessons[0].title, 'Hello & Goodbye');
  assert.deepEqual(
    chapter.lessons.slice(0, 2).map((it) => it.isUnlocked),
    [true, false],
  );

  const lessonUrl = `/api/lessons/${enrollment.id}/1/1`;
  const [lesson, twin] = await Promise.all([
    api('GET', lessonUrl, { token }),
    api('GET', lessonUrl, { token }),
  ]);
  assert.equal(lesson.status, 200, JSON.stringify(lesson.body));
  assert.deepEqual(twin.body, lesson.body);
  assert.equal(lesson.body.exercises.length, 6);
  assert.equal(lesson.body.exercises[2].id, 'ex_3');
  const { questionGuide } = lesson.body.exercises[4];
  assert.doesNotMatch(`${questionGuide.title} ${questionGuide.hint}`, /good evening/i);

  const isPrefetched = async () =>
    (
      await query(
        `SELECT 1 FROM lessons l JOIN chapters c ON c.id = l.chapter_id
         WHERE c.enrollment_id = $1 AND l.lesson_number = 2 AND l.exercises_json IS NOT NULL`,
        [enrollment.id],
      )
    ).length > 0;
  for (let i = 0; i < 50 && !(await isPrefetched()); i += 1) await new Promise((r) => setTimeout(r, 100));
  assert.ok(await isPrefetched());
  assert.equal(lessonsWritten, 2);

  const classmate = await onboard('classmate');
  const shared = await api('GET', `/api/lessons/${classmate.enrollment.id}/1/1`, {
    token: classmate.token,
  });
  assert.deepEqual(shared.body.exercises, lesson.body.exercises);

  const complete = (body) =>
    api('POST', '/api/lessons/complete', {
      token,
      body: { enrollmentId: enrollment.id, chapterNumber: 1, ...body },
    });
  const result = await complete({
    lessonNumber: 1,
    accuracy: 100,
    maxAnswerStreakInLesson: 20,
    firstTryCorrectCount: 6,
    totalQuestionsCount: 6,
  });
  assert.equal(result.status, 200, JSON.stringify(result.body));
  assert.equal(result.body.xpEarned, 15 + 12 + 15);
  assert.equal(result.body.currentStreak, 1);
  assert.equal(result.body.nextLessonNumber, 2);
  assert.equal(result.body.performanceTier, 'PERFECT');
  assert.equal(result.body.reachedChapterMilestone, null);

  const repeat = (
    await complete({ lessonNumber: 1, accuracy: 50, firstTryCorrectCount: 3, totalQuestionsCount: 6 })
  ).body;
  assert.equal(repeat.nextLessonNumber, 2);
  assert.equal(repeat.currentPerfectStreak, 0);
  assert.equal(repeat.bestPerfectStreak, 1);
  assert.equal(repeat.chapterEfficiencyPercent, 75);
  assert.equal((await complete({ lessonNumber: 16, accuracy: 50 })).status, 400);

  const [{ words }] = await query(
    'SELECT introduced_vocab_json AS words FROM user_language_enrollments WHERE id = $1',
    [enrollment.id],
  );
  assert.ok(words.includes('Brot') && words.includes('Käse'));

  for (let n = 2; n <= 15; n += 1) {
    const { body } = await complete({ lessonNumber: n, accuracy: 80 });
    assert.equal(body.chapterCompleted, n === 15);
    if (n === 15) assert.deepEqual([body.nextChapterNumber, body.nextLessonNumber], [2, 1]);
  }
});

test('an AI unit plan renames lessons and is shared', async () => {
  gemini.answer = (prompt) =>
    isUnitPrompt(prompt)
      ? [
          200,
          {
            blockStartChapter: 1,
            blockEndChapter: 10,
            chapters: [
              {
                chapterNumber: 1,
                themeTitle: 'Bonjour Paris',
                description: 'Say hello.',
                lessons: [{ lessonNumber: 1, title: 'Salut', microTopic: 'Hi', archetype: 'X' }],
              },
            ],
          },
        ]
      : [404, null];
  gemini.calls = 0;
  for (const name of ['french_a', 'french_b']) {
    const { token, enrollment } = await onboard(name, 'fr');
    const { body } = await api('GET', `/api/curriculum/${enrollment.id}/chapters/1`, { token });
    assert.equal(body.chapter.title, 'Bonjour Paris');
    assert.equal(body.lessons[0].title, 'Salut');
    assert.equal(body.lessons[0].lessonArchetype, 'VOCAB_INTRO');
    assert.equal(body.lessons[1].title, 'Please & Thank You');
  }
  assert.equal(gemini.calls, 1);
});

test('quota and bad AI output become clear errors', async () => {
  const { token, enrollment } = await onboard('unlucky', 'it');
  const open = (suffix = '') => api('GET', `/api/lessons/${enrollment.id}/1/1${suffix}`, { token });

  const mocked = await open('?mockQuota=true');
  assert.equal(mocked.status, 429);
  assert.equal(mocked.body.retryAfterSeconds, 45);

  gemini.answer = () => [429, { retry: 'in 30s' }];
  const limited = await open();
  assert.equal(limited.status, 429);
  assert.equal(limited.body.code, 'GEMINI_QUOTA_EXCEEDED');

  gemini.answer = () => [200, { nonsense: true }];
  const invalid = await open();
  assert.equal(invalid.status, 502);
  assert.equal(invalid.body.code, 'LESSON_GENERATION_INVALID');

  gemini.answer = () => [404, null];
  const explained = await api('POST', '/api/ai/explain', {
    token,
    body: { languageName: 'Italian', promptText: 'hi', userAnswer: 'a', correctAnswer: 'ciao' },
  });
  assert.match(explained.body.explanation, /ciao/);
});

test('languages can be added, switched and extended', async () => {
  gemini.answer = () => [404, null];
  const { token, enrollment } = await onboard('polyglot');
  const added = await api('POST', '/api/enrollments', {
    token,
    body: { languageCode: 'ja', difficulty: 'fluent' },
  });
  assert.equal(added.body.enrollments.length, 2);
  assert.equal(added.body.activeEnrollment.languageCode, 'ja');

  const switched = await api('POST', `/api/enrollments/${enrollment.id}/activate`, {
    token,
    headers: { 'content-type': 'application/json' },
  });
  assert.equal(switched.status, 200);
  assert.equal(switched.body.activeEnrollment.languageCode, 'de');

  const extended = await api('POST', '/api/curriculum/extend', {
    token,
    body: { enrollmentId: enrollment.id },
  });
  assert.equal(extended.status, 200, JSON.stringify(extended.body));
  assert.equal(extended.body.newTotalChaptersUnlocked, 600);
  assert.equal(extended.body.activeEnrollment.currentChapterNumber, 501);
});

test('an admin approves a difficulty change from the current level on', async () => {
  const learner = await onboard('climber');
  const admin = await signUp(ADMIN_EMAIL);
  assert.equal(admin.user.role, 'admin');
  await query('UPDATE user_language_enrollments SET current_chapter_number = 3 WHERE id = $1', [
    learner.enrollment.id,
  ]);

  const ask = (requestedDifficulty) =>
    api('POST', '/api/difficulty-requests', {
      token: learner.token,
      body: { enrollmentId: learner.enrollment.id, requestedDifficulty },
    });
  assert.equal((await ask('beginner')).status, 400);
  assert.equal((await ask('advanced')).status, 201);
  assert.equal((await ask('advanced')).status, 409);

  const listUrl = '/api/admin/difficulty-requests';
  assert.equal((await api('GET', listUrl, { token: learner.token })).status, 403);
  const { items } = (await api('GET', listUrl, { token: admin.token })).body;
  assert.equal(items.length, 1);
  assert.equal(items[0].userUsername, 'climber');

  const approve = () => api('POST', `${listUrl}/${items[0].id}/approve`, { token: admin.token });
  assert.equal((await approve()).status, 200);
  assert.equal((await approve()).status, 404);
  const tiers = await query(
    `SELECT difficulty_tier AS tier, COUNT(*)::int AS count FROM chapters
     WHERE enrollment_id = $1 GROUP BY 1 ORDER BY 1`,
    [learner.enrollment.id],
  );
  assert.deepEqual(tiers, [
    { tier: 'advanced', count: 498 },
    { tier: 'beginner', count: 2 },
  ]);
});

test('a profile can be edited and an account closed', async () => {
  const { token, user } = await onboard('leaver');
  const updated = await api('PUT', '/api/profile', {
    token,
    body: { displayName: 'New Name', avatarUrl: 'x'.repeat(500_000), timezone: 'Europe/Berlin' },
  });
  assert.equal(updated.status, 200);
  assert.equal(updated.body.user.displayName, 'New Name');
  assert.equal(updated.body.user.timezone, 'Europe/Berlin');
  const cleared = await api('DELETE', '/api/profile/avatar', { token });
  assert.equal(cleared.body.user.avatarUrl, null);
  assert.equal((await api('POST', '/api/profile/avatar', { token })).body.error, 'missing_file');

  const change = (currentPassword) =>
    api('POST', '/api/profile/change-password', {
      token,
      body: { currentPassword, newPassword: 'Changed2026!' },
    });
  assert.equal((await change('nope')).status, 401);
  assert.equal((await change(PASSWORD)).status, 200);

  const remove = (confirmationText) =>
    api('POST', '/api/account/hard-delete', {
      token,
      body: { password: 'Changed2026!', confirmationText },
    });
  assert.equal((await remove('delete')).status, 400);
  assert.equal((await remove('DELETE')).status, 200);
  assert.deepEqual(
    await query(
      'SELECT 1 FROM chapters c JOIN user_language_enrollments e ON e.id = c.enrollment_id WHERE e.user_id = $1',
      [user.id],
    ),
    [],
  );
  assert.equal((await api('GET', '/api/auth/me', { token })).status, 401);
});

test('a deactivated account cannot be used until it is restored', async () => {
  const { token, user } = await signUp('sleeper@openword.test');
  assert.equal((await api('POST', '/api/account/soft-delete', { token })).status, 200);
  assert.equal((await api('GET', '/api/auth/me', { token })).status, 401);
  const login = () => api('POST', '/api/auth/login', { body: { email: user.email, password: PASSWORD } });
  assert.equal((await login()).status, 403);

  const admin = await api('POST', '/api/auth/login', {
    body: { email: ADMIN_EMAIL, password: PASSWORD },
  });
  const restored = await api('POST', `/api/admin/users/${user.id}/restore`, { token: admin.body.token });
  assert.equal(restored.status, 200);
  assert.equal((await login()).status, 200);
});

test('streak reminders need the secret and go out once a day', async () => {
  const { user } = await onboard('dreamer');
  await query(
    `UPDATE users SET current_streak = 5, last_lesson_completed_date = '2020-01-01' WHERE id = $1`,
    [user.id],
  );
  const run = (secret) =>
    api('POST', '/api/cron/streak-reminders', { headers: { authorization: `Bearer ${secret}` } });
  assert.equal((await run('wrong')).status, 401);
  assert.equal((await run('test-cron-secret')).body.streaksReset, 1);
  assert.equal((await run('test-cron-secret')).body.streaksReset, 0);
  const logs = await query(
    `SELECT sent_date::text AS date FROM email_logs WHERE user_id = $1 AND email_type = 'streak_reminder'`,
    [user.id],
  );
  assert.deepEqual(logs, [{ date: todayIn('Asia/Karachi') }]);
});

test('support messages are stored', async () => {
  const contact = (message) =>
    api('POST', '/api/support/contact', {
      body: { name: 'Casey', email: 'casey@openword.test', subject: 'Help', message },
    });
  assert.equal((await contact('short')).status, 400);
  assert.equal((await contact('I cannot open lesson 3.')).status, 201);
  assert.equal((await query('SELECT 1 FROM support_messages')).length, 1);
});

test('repeated sign-in attempts are limited per client', async () => {
  const attempt = (address) =>
    api('POST', '/api/auth/login', {
      headers: { 'x-forwarded-for': address },
      body: { email: '', password: '' },
    });
  for (let i = 0; i < 20; i += 1) {
    assert.equal((await attempt(`198.51.100.${i}, 203.0.113.9`)).status, 400);
  }
  const blocked = await attempt('198.51.100.99, 203.0.113.9');
  assert.equal(blocked.status, 429);
  assert.equal(blocked.body.error, 'rate_limited');
  assert.equal((await attempt('203.0.113.10')).status, 400);
});
