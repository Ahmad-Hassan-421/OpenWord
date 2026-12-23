import assert from 'node:assert/strict';
import { test } from 'node:test';
import { loadConfig } from '../src/config.js';
import { connectionOptions } from '../src/db.js';
import {
  SlidingWindowRateLimiter,
  createJwtService,
  isValidEmail,
  validatePassword,
  validateUsername,
} from '../src/security.js';
import { detectImageFormat } from '../src/services/avatarStorage.js';
import { isStreakExpired, nextStreak, resolveZone, todayIn } from '../src/services/streak.js';

test('weak passwords are rejected', () => {
  for (const weak of ['short', 'alllowercase1!', 'ALLUPPERCASE1!', 'NoDigitsHere!', 'NoSpecial123']) {
    assert.ok(validatePassword(weak), weak);
  }
  assert.equal(validatePassword('OpenWord2026!'), null);
});

test('usernames and email addresses are checked', () => {
  assert.equal(validateUsername('alex_learns'), null);
  assert.ok(validateUsername('ab'));
  assert.ok(validateUsername('bad-handle!'));
  assert.ok(isValidEmail('learner@gmail.com'));
  assert.ok(!isValidEmail('not-an-email'));
});

test('a session token cannot be used as a reset token', () => {
  const jwt = createJwtService({ jwtSecret: 'test' });
  const userId = '00000000-0000-4000-8000-000000000001';
  const session = jwt.generateSessionToken(userId, 'a@b.co', 'user');
  assert.equal(jwt.verifySessionToken(session).userId, userId);
  assert.equal(jwt.verifyResetToken(session), null);
  assert.equal(createJwtService({ jwtSecret: 'other' }).verifySessionToken(session), null);
});

test('the rate limiter counts per key', () => {
  const limiter = new SlidingWindowRateLimiter();
  assert.ok(limiter.allow('a', 2, 1000));
  assert.ok(limiter.allow('a', 2, 1000));
  assert.ok(!limiter.allow('a', 2, 1000));
  assert.ok(limiter.allow('b', 2, 1000));
});

test('streaks follow the calendar of the learner', () => {
  const now = new Date('2026-03-01T20:00:00Z');
  assert.equal(todayIn('Asia/Karachi', now), '2026-03-02');
  assert.equal(todayIn('America/New_York', now), '2026-03-01');
  assert.equal(resolveZone('Not/AZone'), 'UTC');

  assert.equal(nextStreak(4, '2026-02-28', '2026-03-01'), 5);
  assert.equal(nextStreak(4, '2026-03-01', '2026-03-01'), 4);
  assert.equal(nextStreak(4, '2026-02-27', '2026-03-01'), 1);
  assert.equal(nextStreak(0, null, '2026-03-01'), 1);
  assert.ok(isStreakExpired(4, '2026-02-27', '2026-03-01'));
  assert.ok(!isStreakExpired(4, '2026-02-28', '2026-03-01'));
});

test('images are recognised by their content', () => {
  assert.equal(detectImageFormat(Buffer.from([0xff, 0xd8, 0xff, 0xe0])).ext, 'jpg');
  assert.equal(detectImageFormat(Buffer.from('RIFF0000WEBPVP8 ')).ext, 'webp');
  assert.equal(detectImageFormat(Buffer.from('<svg/>')), null);
});

test('database addresses work with and without the jdbc prefix', () => {
  const credentials = { databaseUser: 'u', databasePassword: 'p' };
  const jdbc = connectionOptions({
    databaseUrl: 'jdbc:postgresql://db.example.com/app?sslmode=require',
    ...credentials,
  });
  assert.deepEqual(jdbc, {
    host: 'db.example.com',
    port: 5432,
    database: 'app',
    user: 'u',
    password: 'p',
    ssl: true,
  });
  const plain = connectionOptions({
    databaseUrl: 'postgres://x:y%40z@localhost:5433/app?sslmode=disable',
    ...credentials,
  });
  assert.equal(plain.password, 'y@z');
  assert.equal(plain.ssl, false);
});

test('production refuses to start without a JWT secret', () => {
  assert.throws(() => loadConfig({ env: { APP_ENV: 'production' }, readDotEnv: false }), /JWT_SECRET/);
});
