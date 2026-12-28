import assert from 'node:assert/strict';
import { createHmac } from 'node:crypto';
import { after, before, test } from 'node:test';
import { maskEmail, redactValue } from '../src/log.js';
import { hashToken, verifyHmacSignature } from '../src/security.js';
import { runDataRetentionCleanup } from '../src/services/dataRetention.js';
import { ADMIN_EMAIL, PASSWORD, startTestApp } from './testApp.js';

let server;
let api;
let signUp;
let onboard;
let query;

before(async () => {
  server = await startTestApp({ env: { EMAIL_WEBHOOK_SECRET: 'test-webhook-secret-12345' } });
  ({ api, signUp, onboard, query } = server);
});
after(() => server?.stop());

test('security headers, request id, /ready and /api/v1 alias are present', async () => {
  const ready = await server.app.inject({ method: 'GET', url: '/ready' });
  assert.equal(ready.statusCode, 200);
  assert.equal(ready.json().ready, true);
  assert.equal(ready.headers['x-content-type-options'], 'nosniff');
  assert.equal(ready.headers['x-frame-options'], 'DENY');
  assert.equal(ready.headers['referrer-policy'], 'strict-origin-when-cross-origin');
  assert.equal(ready.headers['x-api-version'], '1');
  assert.ok(ready.headers['x-request-id']);
  assert.match(ready.headers['content-security-policy'], /default-src 'none'/);

  const v1 = await server.app.inject({ method: 'GET', url: '/api/v1/languages' });
  assert.equal(v1.statusCode, 200);
  assert.equal(v1.json().length, 10);
});

test('remote app config endpoint returns version policy and feature flags', async () => {
  const { status, body } = await api('GET', '/api/app/config');
  assert.equal(status, 200);
  assert.equal(typeof body.minSupportedVersion, 'string');
  assert.equal(typeof body.maintenanceMode, 'boolean');
  assert.equal(body.featureFlags.communityEnabled, true);
});

test('refresh token rotation, reuse detection, sessions list and logout work', async () => {
  await signUp('sessions@openword.test');
  const loginRes = await server.app.inject({
    method: 'POST',
    url: '/api/auth/login',
    headers: { 'x-supports-refresh': '1', 'x-device-label': 'Pixel Test' },
    payload: { email: 'sessions@openword.test', password: PASSWORD },
  });
  assert.equal(loginRes.statusCode, 200);
  const first = loginRes.json();
  assert.ok(first.token);
  assert.ok(first.refreshToken);
  assert.ok(first.sessionId);

  // List active sessions (signup + login)
  const sessions = await api('GET', '/api/auth/sessions', { token: first.token });
  assert.equal(sessions.status, 200);
  assert.equal(sessions.body.length, 2);
  assert.ok(sessions.body.some((s) => s.isCurrent));

  // Rotate refresh token
  const rotatedRes = await api('POST', '/api/auth/refresh', {
    body: { refreshToken: first.refreshToken },
  });
  assert.equal(rotatedRes.status, 200);
  const rotated = rotatedRes.body;
  assert.notEqual(rotated.refreshToken, first.refreshToken);

  // Replay old refresh token → triggers reuse detection & revokes family
  const replay = await api('POST', '/api/auth/refresh', {
    body: { refreshToken: first.refreshToken },
  });
  assert.equal(replay.status, 401);
  assert.equal(replay.body.error, 'session_compromised');

  // New token in same family is now revoked too
  const afterReplay = await api('POST', '/api/auth/refresh', {
    body: { refreshToken: rotated.refreshToken },
  });
  assert.equal(afterReplay.status, 401);
});

test('repeated failed logins trigger temporary lockout and audit logs', async () => {
  const { user } = await signUp('lockout@openword.test');
  for (let i = 0; i < 5; i += 1) {
    const res = await api('POST', '/api/auth/login', {
      body: { email: 'lockout@openword.test', password: 'WrongPassword1!' },
    });
    assert.equal(res.status, 401);
    assert.equal(res.body.error, 'invalid_credentials');
  }
  const locked = await api('POST', '/api/auth/login', {
    body: { email: 'lockout@openword.test', password: PASSWORD },
  });
  assert.equal(locked.status, 429);
  assert.equal(locked.body.error, 'account_locked');

  const logs = await query('SELECT action FROM audit_logs WHERE actor_user_id = $1', [user.id]);
  assert.ok(logs.some((r) => r.action === 'auth.lockout'));
});

test('notification preferences, data export, in-app notifications, and unsubscribe work', async () => {
  const { token, user } = await signUp('privacy@openword.test');

  // Preferences
  const initialPrefs = await api('GET', '/api/profile/preferences', { token });
  assert.equal(initialPrefs.status, 200);
  assert.equal(initialPrefs.body.streakEmails, true);

  const updatedPrefs = await api('PUT', '/api/profile/preferences', {
    token,
    body: { streakEmails: false, streakPushes: true, communityPushes: false, productEmails: false },
  });
  assert.equal(updatedPrefs.status, 200);
  assert.equal(updatedPrefs.body.streakEmails, false);

  // Data export requires password verification
  const badExport = await api('POST', '/api/profile/data-export', {
    token,
    body: { password: 'WrongPassword1!' },
  });
  assert.equal(badExport.status, 401);

  const goodExport = await api('POST', '/api/profile/data-export', {
    token,
    body: { password: PASSWORD },
  });
  assert.equal(goodExport.status, 200);
  assert.equal(goodExport.body.schemaVersion, '1.0');
  assert.equal(goodExport.body.profile.email, 'privacy@openword.test');
  assert.ok(Array.isArray(goodExport.body.consents));
  assert.equal(goodExport.body.notificationPreferences.streakEmails, false);

  // In-app notifications
  await query(
    `INSERT INTO in_app_notifications (user_id, category, title, body) VALUES ($1, 'streak', 'Keep going', 'Test')`,
    [user.id],
  );
  const notifs = await api('GET', '/api/notifications', { token });
  assert.equal(notifs.status, 200);
  assert.equal(notifs.body.unreadCount, 1);
  assert.equal(notifs.body.items.length, 1);

  const readAll = await api('POST', '/api/notifications/read-all', { token });
  assert.equal(readAll.status, 200);
  const afterRead = await api('GET', '/api/notifications', { token });
  assert.equal(afterRead.body.unreadCount, 0);

  // FCM token delete on logout
  await api('POST', '/api/notifications/fcm-token', { token, body: { fcmToken: 'abc123token' } });
  const delFcm = await api('DELETE', '/api/notifications/fcm-token', { token });
  assert.equal(delFcm.status, 200);

  // Unsubscribe with invalid token is rejected
  const badUnsub = await api('POST', '/api/unsubscribe', { body: { token: 'invalid' } });
  assert.equal(badUnsub.status, 401);
});

test('lesson completion idempotency key prevents double XP', async () => {
  const { token, enrollment } = await onboard('idemp');
  const key = 'lesson-complete-test-key-001';
  const payload = {
    enrollmentId: enrollment.id,
    chapterNumber: 1,
    lessonNumber: 1,
    accuracy: 100,
    isPerfectLesson: true,
  };
  const first = await server.app.inject({
    method: 'POST',
    url: '/api/lessons/complete',
    headers: { authorization: `Bearer ${token}`, 'idempotency-key': key },
    payload,
  });
  const second = await server.app.inject({
    method: 'POST',
    url: '/api/lessons/complete',
    headers: { authorization: `Bearer ${token}`, 'idempotency-key': key },
    payload,
  });
  assert.equal(first.statusCode, 200);
  assert.equal(second.statusCode, 200);
  assert.equal(first.json().totalXp, second.json().totalXp);
});

test('email webhook rejects bad signatures and suppresses bounces with valid HMAC-SHA256', async () => {
  const payload = { email: 'bounce@example.com', event: 'hard_bounce' };
  const raw = JSON.stringify(payload);
  const sig = createHmac('sha256', 'test-webhook-secret-12345').update(raw).digest('hex');

  const bad = await server.app.inject({
    method: 'POST',
    url: '/api/webhooks/email',
    headers: { 'x-openword-signature': 'deadbeef' },
    payload,
  });
  assert.equal(bad.statusCode, 401);

  const ok = await server.app.inject({
    method: 'POST',
    url: '/api/webhooks/email',
    headers: { 'x-openword-signature': `sha256=${sig}` },
    payload,
  });
  assert.equal(ok.statusCode, 200);
  const row = await query('SELECT reason FROM email_suppressions WHERE email = $1', ['bounce@example.com']);
  assert.equal(row[0].reason, 'hard_bounce');
});

test('admin audit logs endpoint is protected by RBAC', async () => {
  const { token: userToken } = await signUp('regular@openword.test');
  assert.equal((await api('GET', '/api/admin/audit-logs', { token: userToken })).status, 403);

  const { token: adminToken } = await signUp(ADMIN_EMAIL);
  const res = await api('GET', '/api/admin/audit-logs', { token: adminToken });
  assert.equal(res.status, 200);
  assert.ok(Array.isArray(res.body.items));
});

test('structured log redaction, hashing, HMAC helper and retention cleanup work', async () => {
  assert.equal(maskEmail('user@example.com'), 'u***@example.com');
  const redacted = redactValue({
    password: 'secret',
    nested: { authorization: 'Bearer abc.def.ghi', ok: 'visible' },
  });
  assert.equal(redacted.password, '[REDACTED]');
  assert.equal(redacted.nested.authorization, '[REDACTED]');
  assert.equal(redacted.nested.ok, 'visible');
  assert.equal(hashToken('hello').length, 64);
  assert.equal(verifyHmacSignature('abc', 'wrong', 'secret'), false);

  const retention = await runDataRetentionCleanup(server.db ?? { query });
  assert.equal(typeof retention.expired_otps, 'number');
});
