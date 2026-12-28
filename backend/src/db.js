import pg from 'pg';
import { log } from './log.js';
import { ensureSchema } from './schema.js';

const { builtins } = pg.types;
const INIT_RETRY_MS = 10_000;
const MAX_ATTEMPTS = 3;
const SLOW_QUERY_MS = 500;
/** Serialization failure, deadlock, and a unique row that a concurrent request inserted first. */
const RETRYABLE_CODES = new Set(['40001', '40P01', '23505']);

/** Dates stay `YYYY-MM-DD` strings and timestamps become ISO-8601 UTC strings, keeping microseconds. */
const parsers = {
  [builtins.DATE]: (value) => value,
  [builtins.INT8]: Number,
  [builtins.TIMESTAMPTZ]: (value) =>
    /\+00$/.test(value) ? `${value.slice(0, -3).replace(' ', 'T')}Z` : new Date(value).toISOString(),
};
const types = {
  getTypeParser: (oid, format) => parsers[oid] ?? pg.types.getTypeParser(oid, format),
};

export function connectionOptions({ databaseUrl, databaseUser, databasePassword }) {
  const raw = databaseUrl.trim().replace(/^jdbc:/, '');
  const url = new URL(/^postgres(ql)?:\/\//.test(raw) ? raw : `postgres://${raw}`);
  return {
    host: url.hostname,
    port: Number(url.port) || 5432,
    database: decodeURIComponent(url.pathname.slice(1)) || 'neondb',
    user: decodeURIComponent(url.username) || databaseUser,
    password: decodeURIComponent(url.password) || databasePassword,
    ssl: url.searchParams.get('sslmode') !== 'disable',
  };
}

export class Database {
  #course;
  #pool = null;
  #ready = false;
  #initializing = null;
  #lastAttemptAt = 0;
  #initError = 'DATABASE_URL is not configured.';

  /** `course` fills in the chapters of learners when the stored course was replaced. */
  constructor(config, course) {
    this.#course = course;
    if (!config.databaseUrl) return;
    this.#initError = 'Database has not been initialized.';
    this.#pool = new pg.Pool({
      ...connectionOptions(config),
      types,
      max: 5,
      idleTimeoutMillis: 30_000,
      connectionTimeoutMillis: 10_000,
      statement_timeout: 15_000,
      keepAlive: true,
    });
    this.#pool.on('error', (error) => log.warn(`Idle database connection dropped: ${error.message}`));
  }

  /** Creates missing tables. A failure is remembered and retried by the next request that needs the database. */
  async init() {
    if (this.#ready || !this.#pool) return this.#ready;
    if (this.#initializing) return this.#initializing;
    if (Date.now() - this.#lastAttemptAt < INIT_RETRY_MS) return false;

    this.#lastAttemptAt = Date.now();
    this.#initializing = this.#run((q) => ensureSchema(q, this.#course))
      .then(() => {
        this.#ready = true;
        log.info('Connected to Postgres and verified the schema.');
        return true;
      })
      .catch((error) => {
        this.#initError = error.message || 'Unknown database initialization error';
        log.error('Failed to initialize the database.', error);
        return false;
      })
      .finally(() => {
        this.#initializing = null;
      });
    return this.#initializing;
  }

  async query(sql, params) {
    await this.#requireReady();
    const start = Date.now();
    const result = await this.#pool.query(sql, params);
    const elapsed = Date.now() - start;
    if (elapsed >= SLOW_QUERY_MS) {
      log.warn('Slow database query detected.', { elapsedMs: elapsed, sql: sql.slice(0, 140) });
    }
    return result.rows;
  }

  async one(sql, params) {
    return (await this.query(sql, params))[0] ?? null;
  }

  /** Runs `work(q)` in a transaction, where `q(sql, params)` resolves to the rows. */
  async tx(work) {
    await this.#requireReady();
    return this.#run(work);
  }

  async health() {
    if (!this.#pool)
      return { connected: false, status: 'not_configured', message: this.#initError, languageCount: 0 };
    if (!(await this.init())) {
      return {
        connected: false,
        status: 'not_configured',
        message: 'Database is not reachable.',
        languageCount: 0,
      };
    }
    try {
      const { count } = await this.one('SELECT COUNT(*) AS count FROM languages');
      return {
        connected: true,
        status: 'connected',
        message: 'Neon PostgreSQL connection healthy',
        languageCount: count,
      };
    } catch (error) {
      log.error('Database health query failed.', error);
      return { connected: false, status: 'error', message: 'Database health query failed', languageCount: 0 };
    }
  }

  async close() {
    await this.#pool?.end();
  }

  async #requireReady() {
    if (this.#ready || (await this.init())) return;
    throw Object.assign(new Error(this.#initError), { isDatabaseError: true });
  }

  async #run(work) {
    for (let attempt = 1; ; attempt += 1) {
      const client = await this.#pool.connect();
      let broken;
      try {
        await client.query('BEGIN ISOLATION LEVEL REPEATABLE READ');
        const result = await work(async (sql, params) => (await client.query(sql, params)).rows);
        await client.query('COMMIT');
        return result;
      } catch (error) {
        await client.query('ROLLBACK').catch((rollbackError) => {
          broken = rollbackError;
        });
        if (!RETRYABLE_CODES.has(error.code) || attempt >= MAX_ATTEMPTS) throw error;
      } finally {
        client.release(broken);
      }
    }
  }
}

export const isDatabaseError = (error) => error instanceof pg.DatabaseError || error.isDatabaseError === true;

/** For jsonb parameters: `pg` would otherwise send a JavaScript array as a Postgres array. */
export const jsonb = (value) => (value == null ? null : JSON.stringify(value));
