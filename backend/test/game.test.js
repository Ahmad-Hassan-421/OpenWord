import assert from 'node:assert/strict';
import { after, before, test } from 'node:test';
import { outcomeOf, weekStart } from '../src/game/leagues.js';
import { startTestApp } from './testApp.js';

let server;
let api;
let onboard;
let complete;
let query;

/** The database as v2 left it: one learner in the middle of the old course. */
async function prepareV2(sql) {
  const { ensureSchema } = await import('../src/schema.js');
  const q = async (text, params) => (await sql.query(text, params)).rows;
  await sql.query('BEGIN');
  await ensureSchema(q, { fillEmptyEnrollments: async () => {} });
  await sql.query('COMMIT');
  await q("DELETE FROM schema_migrations WHERE id = 'v3_course_reset_006'");
  const [{ id: userId }] = await q(
    `INSERT INTO users (email, password_hash, display_name, username, onboarding_completed, total_xp, current_streak)
     VALUES ('veteran@openword.test', 'x', 'Veteran', 'veteran', true, 900, 4) RETURNING id`,
  );
  const [{ id: enrollmentId }] = await q(
    `INSERT INTO user_language_enrollments (user_id, language_id, difficulty, current_chapter_number, current_lesson_number)
     SELECT $1, id, 'beginner', 3, 7 FROM languages WHERE code = 'ur' RETURNING id`,
    [userId],
  );
  const [{ id: chapterId }] = await q(
    `INSERT INTO chapters (enrollment_id, language_id, chapter_number, title, description, chapter_type, difficulty_tier, cefr_level)
     SELECT $1, id, 1, 'Old chapter', 'Old', 'standard', 'beginner', 'A1' FROM languages WHERE code = 'ur' RETURNING id`,
    [enrollmentId],
  );
  await q(
    `INSERT INTO lessons (chapter_id, section_number, lesson_number, title, focus_area, is_completed, best_accuracy)
     SELECT $1, 1, n, 'Old lesson', 'Old', n <= 2, 90 FROM generate_series(1, 3) AS n`,
    [chapterId],
  );
}

before(async () => {
  server = await startTestApp({ prepare: prepareV2 });
  ({ api, onboard, complete, query } = server);
});
after(() => server?.stop());

const setXp = (username, xp) =>
  query('UPDATE league_members m SET xp = $2 FROM users u WHERE u.id = m.user_id AND u.username = $1', [
    username,
    xp,
  ]);

test('v3 starts everyone at the first lesson and keeps XP, streaks and a copy of the old progress', async () => {
  assert.equal((await api('GET', '/health')).status, 200);
  const [learner] = await query(
    `SELECT u.total_xp, u.current_streak, u.lessons_completed, e.current_chapter_number, e.current_lesson_number,
       e.total_chapters_unlocked, e.id AS enrollment_id
     FROM users u JOIN user_language_enrollments e ON e.user_id = u.id WHERE u.username = 'veteran'`,
  );
  assert.equal(learner.total_xp, 900);
  assert.equal(learner.current_streak, 4);
  assert.equal(learner.lessons_completed, 2);
  assert.deepEqual([learner.current_chapter_number, learner.current_lesson_number], [1, 1]);
  const chapters = await query(
    'SELECT title FROM chapters WHERE enrollment_id = $1 ORDER BY chapter_number',
    [learner.enrollment_id],
  );
  assert.equal(chapters.length, learner.total_chapters_unlocked);
  assert.equal(chapters[0].title, 'Greetings');
  assert.equal((await query('SELECT 1 FROM archived_progress_v2')).length, 2);
  assert.equal((await query('SELECT current_lesson_number AS n FROM archived_enrollments_v2'))[0].n, 7);
  assert.equal((await query("SELECT 1 FROM user_gifts WHERE gift_key = 'welcome_v3'")).length, 1);
});

test('nine lessons finish a puzzle, and only finished avatars can be worn', async () => {
  const learner = await onboard('puzzler');
  const { token } = learner;
  const first = (await complete(learner, 1)).body.rewards;
  assert.deepEqual([first.puzzle.piecesBefore, first.puzzle.pieces, first.puzzle.isComplete], [0, 1, false]);
  assert.ok(first.achievements.some((it) => it.code === 'first_steps'));
  const { avatarId } = first.puzzle;
  const wear = (body) => api('PUT', '/api/avatars/current', { token, body });
  assert.equal((await wear({ avatarId })).status, 403);

  assert.equal((await complete(learner, 1)).body.rewards.puzzle, null);
  for (let n = 2; n <= 8; n += 1) await complete(learner, n);
  const ninth = (await complete(learner, 9)).body.rewards;
  assert.equal(ninth.puzzle.isComplete, true);
  assert.deepEqual(
    ninth.newAvatars.map((it) => it.id),
    [avatarId],
  );
  const worn = await wear({ avatarId });
  assert.equal(worn.body.user.avatarUrl, `https://api.openword.test/avatars/${avatarId}.webp`);

  const collection = (await api('GET', '/api/avatars', { token })).body;
  assert.equal(collection.avatars.length, 45);
  assert.equal(collection.avatars.filter((it) => it.isUnlocked).length, 4);
  assert.notEqual(collection.currentPuzzleId, avatarId);

  const locked = 'https://api.openword.test/avatars/45.webp';
  const cheat = await api('PUT', '/api/profile', {
    token,
    body: { displayName: 'puzzler', avatarUrl: locked },
  });
  assert.equal(cheat.body.error, 'avatar_locked');
  const custom = await wear({ custom: '1-2-3-4-5-6-7-8-9-10-11-12' });
  assert.match(custom.body.user.avatarUrl, /\/avatars\/custom\/1-2-3-4-5-6-7-8-9-10-11-12\.webp$/);
  assert.equal((await wear({ custom: '1-2' })).status, 400);

  const picture = await server.app.inject({ url: `/avatars/${avatarId}.webp` });
  assert.deepEqual([picture.statusCode, picture.headers['content-type']], [200, 'image/webp']);
  assert.equal((await server.app.inject({ url: '/avatars/custom/1-2.webp' })).statusCode, 200);
  assert.equal((await server.app.inject({ url: '/avatars/99.webp' })).statusCode, 404);
});

test('a finished chapter brings a gift that opens once', async () => {
  const learner = await onboard('gifted');
  const { token } = learner;
  for (let n = 1; n <= 9; n += 1) await complete(learner, n);
  const { gifts } = (await complete(learner, 10)).body.rewards;
  assert.equal(gifts.length, 1);
  assert.deepEqual((await api('GET', '/api/gifts', { token })).body, gifts);
  const open = () => api('POST', `/api/gifts/${gifts[0].id}/open`, { token });
  const opened = await open();
  assert.equal(opened.status, 200, JSON.stringify(opened.body));
  assert.ok(opened.body.amount > 0);
  assert.equal((await open()).status, 404);
  assert.equal((await complete(learner, 10)).body.rewards.gifts.length, 0);
});

test('achievements show progress and how rare they are', async () => {
  const learner = await onboard('achiever');
  await complete(learner, 1, { accuracy: 100 });
  const list = (await api('GET', '/api/achievements', { token: learner.token })).body;
  const byCode = new Map(list.map((it) => [it.code, it]));
  assert.ok(byCode.get('perfect_1').unlockedAt);
  assert.deepEqual([byCode.get('lessons_10').progress, byCode.get('lessons_10').unlockedAt], [1, null]);
  assert.equal(byCode.get('streak_365').rarity, 'legendary');
  assert.ok(byCode.get('perfect_1').ownedByPercent > 0);
});

test('league rules', () => {
  assert.equal(outcomeOf({ tier: 0, rank: 1, xp: 150 }), 'promoted');
  assert.equal(outcomeOf({ tier: 0, rank: 1, xp: 149 }), 'stayed');
  assert.equal(outcomeOf({ tier: 0, rank: 5, xp: 900 }), 'stayed');
  assert.equal(outcomeOf({ tier: 2, rank: 5, xp: 900 }), 'demoted');
  assert.equal(outcomeOf({ tier: 6, rank: 1, xp: 9000 }), 'stayed');
  assert.equal(weekStart(new Date('2026-12-27T23:59:00Z')), '2026-12-21');
  assert.equal(weekStart(new Date('2026-12-28T00:00:00Z')), '2026-12-28');
});

test('a league week ends with promotions, demotions and a gift', async () => {
  await query('DELETE FROM league_groups');
  const names = Array.from({ length: 16 }, (_, i) => `racer_${String(i).padStart(2, '0')}`);
  const racers = [];
  for (const name of names) racers.push(await onboard(name));
  await query("UPDATE users SET league_tier = 1, best_league_tier = 1 WHERE username LIKE 'racer%'");
  for (const racer of racers) await complete(racer, 1);
  const groups = await query('SELECT member_count FROM league_groups WHERE tier = 1 ORDER BY member_count');
  assert.deepEqual(
    groups.map((it) => it.member_count),
    [1, 15],
  );

  await query('UPDATE league_members SET xp = 10');
  for (const [i, xp] of [700, 600, 500, 200].entries()) await setXp(names[i], xp);
  const league = (await api('GET', '/api/league', { token: racers[0].token })).body;
  assert.equal(league.name, 'Silver');
  assert.equal(league.members.length, 15);
  assert.equal(league.members[0].username, names[0]);
  assert.equal(league.members[0].isMe, true);
  assert.equal(league.members[0].languageName, 'German');
  assert.equal(league.minXp, 250);

  await query('UPDATE league_groups SET week_start = week_start - 7');
  await query('UPDATE league_members SET week_start = week_start - 7');
  const results = await Promise.all(
    [0, 3, 6].map(async (i) => (await api('GET', '/api/league', { token: racers[i].token })).body),
  );
  assert.deepEqual(
    results.map((it) => it.lastResult.outcome),
    ['promoted', 'stayed', 'demoted'],
  );
  assert.deepEqual(
    results.map((it) => it.tier),
    [2, 1, 0],
  );
  assert.equal(results[0].lastResult.giftAvatarId, 18);
  assert.equal(results[0].members.length, 0);
  const { avatars } = (await api('GET', '/api/avatars', { token: racers[0].token })).body;
  assert.equal(avatars.find((it) => it.id === 18).isUnlocked, true);

  await api('POST', '/api/league/result-seen', { token: racers[0].token });
  assert.equal((await api('GET', '/api/league', { token: racers[0].token })).body.lastResult, null);
});

test('learners can post, like, report and block', async () => {
  const [author, fan] = [await onboard('author'), await onboard('fan')];
  await complete(author, 1);
  const post = (who, body) => api('POST', '/api/community/posts', { token: who.token, body });
  assert.equal((await post(author, { body: ' ' })).body.error, 'empty_post');
  assert.equal((await post(author, { body: 'go to www.example.com' })).body.error, 'links_not_allowed');
  assert.equal((await post(author, { body: 'x'.repeat(281) })).body.error, 'post_too_long');
  const share = (attachmentValue) =>
    post(author, { body: 'Look!', attachmentKind: 'achievement', attachmentValue });
  assert.equal((await share('streak_365')).body.error, 'not_owned');
  const created = await share('first_steps');
  assert.equal(created.status, 201, JSON.stringify(created.body));
  assert.equal(created.body.post.attachment.title, 'First Steps');
  assert.ok(created.body.achievements.some((it) => it.code === 'first_post'));

  const feed = async () => (await api('GET', '/api/community/posts?limit=1', { token: fan.token })).body;
  assert.equal((await feed()).posts[0].username, 'author');
  const url = `/api/community/posts/${created.body.post.id}`;
  assert.deepEqual((await api('POST', `${url}/like`, { token: fan.token })).body, {
    isLiked: true,
    likeCount: 1,
  });
  assert.equal((await api('POST', `${url}/like`, { token: fan.token })).body.likeCount, 1);
  assert.equal((await feed()).posts[0].isLiked, true);
  assert.equal((await api('DELETE', `${url}/like`, { token: fan.token })).body.likeCount, 0);
  assert.equal((await api('DELETE', url, { token: fan.token })).status, 403);
  assert.equal(
    (await api('POST', `${url}/report`, { token: fan.token, body: { reason: 'spam' } })).status,
    200,
  );

  const second = (await post(author, { body: 'Second' })).body.post;
  const page = await feed();
  assert.equal(page.posts[0].id, second.id);
  const next = await api('GET', `/api/community/posts?limit=1&before=${page.nextBefore}`, {
    token: fan.token,
  });
  assert.equal(next.body.posts[0].id, created.body.post.id);

  const profile = (await api('GET', '/api/players/author', { token: fan.token })).body;
  assert.equal(profile.lessonsCompleted, 1);
  assert.ok(!('email' in profile) && !('id' in profile));
  assert.equal((await api('POST', '/api/community/blocks/author', { token: fan.token })).status, 200);
  assert.ok((await feed()).posts.every((it) => it.username !== 'author'));
  assert.equal((await api('DELETE', url, { token: author.token })).status, 200);
});
