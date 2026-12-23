import { buildApp } from './src/app.js';
import { loadConfig } from './src/config.js';
import { log } from './src/log.js';

async function start() {
  const config = loadConfig();
  const app = await buildApp(config);
  await app.listen({ port: config.port, host: '0.0.0.0' });
  log.info(`${config.appName} API is listening on port ${config.port}.`);

  for (const signal of ['SIGINT', 'SIGTERM']) {
    process.once(signal, async () => {
      await app.close();
      process.exit(0);
    });
  }
}

// Hostinger loads this file with require(), which does not allow a top-level await.
start().catch((error) => {
  log.error('The server could not start.', error);
  process.exit(1);
});
