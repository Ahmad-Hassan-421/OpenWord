import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import { once } from 'node:events';
import { mkdtemp, rm } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { test } from 'node:test';
import { fileURLToPath } from 'node:url';

test('the server starts when it is loaded with require(), as Hostinger does', async () => {
  // Started in an empty folder, so that a developer's .env and its real database are not used.
  const cwd = await mkdtemp(join(tmpdir(), 'openword-server-'));
  const entry = fileURLToPath(new URL('../server.js', import.meta.url));
  const server = spawn(process.execPath, ['-e', `require(${JSON.stringify(entry)})`], {
    cwd,
    env: { ...process.env, PORT: '18473', DATABASE_URL: '', APP_ENV: 'test', LOG_LEVEL: 'info' },
  });
  let output = '';
  server.stdout.on('data', (chunk) => (output += chunk));
  server.stderr.on('data', (chunk) => (output += chunk));
  try {
    for (let i = 0; i < 100 && !output.includes('is listening') && server.exitCode === null; i += 1) {
      await new Promise((resolve) => setTimeout(resolve, 100));
    }
    assert.match(output, /is listening on port 18473/);
    const response = await fetch('http://127.0.0.1:18473/');
    assert.equal((await response.json()).status, 'running');
  } finally {
    if (server.exitCode === null) {
      server.kill();
      await once(server, 'exit');
    }
    await rm(cwd, { recursive: true, force: true });
  }
});
