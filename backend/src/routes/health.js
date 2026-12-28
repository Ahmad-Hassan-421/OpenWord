const STORAGE_KEYS = {
  AWS_ENDPOINT_URL_S3: 'awsEndpointUrlS3',
  AWS_ACCESS_KEY_ID: 'awsAccessKeyId',
  AWS_SECRET_ACCESS_KEY: 'awsSecretAccessKey',
  AVATAR_BUCKET_NAME: 'avatarBucketName',
};

export function healthRoutes(app, { config, db }) {
  app.get('/', () => ({ app: config.appName, status: 'running', healthEndpoint: '/health', readyEndpoint: '/ready' }));

  app.get('/health', async (request, reply) => {
    const health = await db.health();
    reply.code(health.connected ? 200 : 503);
    return {
      app: config.appName,
      environment: config.appEnv,
      status: health.connected ? 'ok' : 'degraded',
      database: health.status,
      databaseMessage: health.message,
      supportedLanguagesCount: health.languageCount,
      objectStorage: config.isObjectStorageConfigured ? 'configured' : 'not_configured',
      // Only expose missing env key names outside production to avoid configuration disclosure.
      ...(!config.isProduction
        ? {
            missingEnvKeys: config.missingKeys,
            missingObjectStorageKeys: Object.keys(STORAGE_KEYS).filter((key) => !config[STORAGE_KEYS[key]]),
          }
        : {}),
    };
  });

  /** Readiness probe for load balancers & uptime monitors (08.07). */
  app.get('/ready', async (request, reply) => {
    const health = await db.health();
    const ready = health.connected && !config.maintenanceMode;
    reply.code(ready ? 200 : 503);
    return {
      ready,
      database: health.connected ? 'up' : 'down',
      maintenance: Boolean(config.maintenanceMode),
    };
  });
}
