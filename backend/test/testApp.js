import assert from 'node:assert/strict';
import { mkdtemp, rm } from 'node:fs/promises';
import { createServer } from 'node:http';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import EmbeddedPostgres from 'embedded-postgres';
import pg from 'pg';
import { buildApp } from '../src/app.js';
import { loadConfig } from '../src/config.js';

export const PASSWORD = 'OpenWord2026!';
export const ADMIN_EMAIL = 'admin@openword.test';

const freePort = () =>
  new Promise((resolve) => {
    const server = createServer().listen(0, '127.0.0.1', () => {
      const { port } = server.address();
      server.close(() => resolve(port));
    });
  });

/** Starts the API on a throwaway database. `prepare(sql)` runs before the API first connects to it. */
export async function startTestApp({ prepare, env = {} } = {}) {
  const dataDir = await mkdtemp(join(tmpdir(), 'openword-test-'));
  const port = await freePort();
  const postgres = new EmbeddedPostgres({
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
  const sql = new pg.Client({ connectionString: databaseUrl.split('?')[0] });
  await sql.connect();
  await prepare?.(sql);
  const app = await buildApp(
    loadConfig({
      readDotEnv: false,
      env: {
        APP_ENV: 'test',
        DATABASE_URL: databaseUrl,
        JWT_SECRET: 'test-jwt-secret',
        CRON_SECRET: 'test-cron-secret',
        PUBLIC_URL: 'https://api.openword.test',
        ADMIN_EMAIL,
        ...env,
      },
    }),
  );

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

  async function onboard(name, languageCode = 'de', difficulty = 'beginner') {
    const account = await signUp(`${name}@openword.test`);
    const { status, body } = await api('POST', '/api/onboarding/complete', {
      token: account.token,
      body: { displayName: name, username: name, languageCode, difficulty },
    });
    assert.equal(status, 200, JSON.stringify(body));
    return { ...account, enrollment: body.activeEnrollment };
  }

  const complete = ({ token, enrollment }, lessonNumber, fields = {}) =>
    api('POST', '/api/lessons/complete', {
      token,
      body: { enrollmentId: enrollment.id, chapterNumber: 1, lessonNumber, accuracy: 80, ...fields },
    });

  return {
    app,
    databaseUrl,
    api,
    signUp,
    onboard,
    complete,
    query: async (text, params) => (await sql.query(text, params)).rows,
    async stop() {
      await app.close();
      await sql.end();
      await postgres.stop();
      await rm(dataDir, { recursive: true, force: true, maxRetries: 5 }).catch(() => {});
    },
  };
}
