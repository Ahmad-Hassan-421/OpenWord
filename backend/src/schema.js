import { SUPPORTED_LANGUAGES } from './languages.js';

const id = 'id uuid PRIMARY KEY DEFAULT gen_random_uuid()';
const createdAt = 'created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP';
const ref = (table, onDelete = 'CASCADE') =>
  `uuid ${onDelete === 'CASCADE' ? 'NOT NULL ' : ''}REFERENCES ${table}(id) ON DELETE ${onDelete}`;

/**
 * Idempotent and additive only: every statement is a no-op on a database that already has the
 * table, so starting the server can never drop, truncate or rewrite user data.
 */
const STATEMENTS = [
  `CREATE TABLE IF NOT EXISTS schema_migrations (
    id varchar(100) PRIMARY KEY,
    applied_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
  )`,
  `CREATE TABLE IF NOT EXISTS users (
    ${id},
    email text NOT NULL,
    password_hash text NOT NULL,
    display_name text NOT NULL,
    username text NOT NULL,
    avatar_url text,
    avatar_object_key varchar(512),
    role varchar(20) NOT NULL DEFAULT 'user',
    timezone varchar(64) NOT NULL DEFAULT 'UTC',
    current_streak integer NOT NULL DEFAULT 0,
    longest_streak integer NOT NULL DEFAULT 0,
    current_perfect_streak integer NOT NULL DEFAULT 0,
    best_perfect_streak integer NOT NULL DEFAULT 0,
    best_answer_streak integer NOT NULL DEFAULT 0,
    last_lesson_completed_date date,
    total_xp integer NOT NULL DEFAULT 0,
    onboarding_completed boolean NOT NULL DEFAULT false,
    privacy_policy_accepted_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    privacy_policy_version varchar(20) NOT NULL DEFAULT '1.0',
    fcm_token text,
    deleted_at timestamptz,
    ${createdAt},
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
  )`,
  'CREATE UNIQUE INDEX IF NOT EXISTS idx_users_email ON users (email)',
  'CREATE UNIQUE INDEX IF NOT EXISTS idx_users_username ON users (username)',
  'CREATE UNIQUE INDEX IF NOT EXISTS idx_users_username_lower ON users (LOWER(username))',
  `CREATE TABLE IF NOT EXISTS password_reset_otps (
    ${id},
    user_id ${ref('users')},
    email text NOT NULL,
    otp_hash text NOT NULL,
    attempts integer NOT NULL DEFAULT 0,
    expires_at timestamptz NOT NULL,
    used_at timestamptz,
    ${createdAt}
  )`,
  'CREATE INDEX IF NOT EXISTS idx_otp_email ON password_reset_otps (email)',
  `CREATE TABLE IF NOT EXISTS languages (
    ${id},
    code varchar(10) NOT NULL,
    name text NOT NULL,
    native_name text NOT NULL,
    is_rtl boolean NOT NULL DEFAULT false,
    tts_locale varchar(20) NOT NULL,
    description text NOT NULL
  )`,
  'CREATE UNIQUE INDEX IF NOT EXISTS idx_languages_code ON languages (code)',
  `CREATE TABLE IF NOT EXISTS user_language_enrollments (
    ${id},
    user_id ${ref('users')},
    language_id ${ref('languages')},
    difficulty varchar(20) NOT NULL,
    current_chapter_number integer NOT NULL DEFAULT 1,
    current_lesson_number integer NOT NULL DEFAULT 1,
    total_chapters_unlocked integer NOT NULL DEFAULT 500,
    language_xp integer NOT NULL DEFAULT 0,
    is_active boolean NOT NULL DEFAULT true,
    introduced_vocab_json jsonb NOT NULL DEFAULT '[]'::jsonb,
    ${createdAt}
  )`,
  'CREATE UNIQUE INDEX IF NOT EXISTS uq_enrollment_user_language ON user_language_enrollments (user_id, language_id)',
  'CREATE INDEX IF NOT EXISTS idx_enrollment_user_active ON user_language_enrollments (user_id, is_active)',
  `CREATE TABLE IF NOT EXISTS chapters (
    ${id},
    enrollment_id ${ref('user_language_enrollments')},
    language_id ${ref('languages')},
    chapter_number integer NOT NULL,
    title text NOT NULL,
    description text NOT NULL,
    chapter_type varchar(20) NOT NULL,
    difficulty_tier varchar(20) NOT NULL,
    cefr_level varchar(16) NOT NULL,
    target_word_count_range varchar(32) NOT NULL DEFAULT '3-5 words',
    is_completed boolean NOT NULL DEFAULT false,
    lessons_completed_count integer NOT NULL DEFAULT 0,
    total_questions_answered integer NOT NULL DEFAULT 0,
    total_correct_first_try integer NOT NULL DEFAULT 0,
    guidebook_json jsonb,
    syllabus_metadata jsonb,
    ${createdAt}
  )`,
  'CREATE UNIQUE INDEX IF NOT EXISTS uq_chapter_enrollment_num ON chapters (enrollment_id, chapter_number)',
  'CREATE INDEX IF NOT EXISTS idx_chapters_enrollment_completed ON chapters (enrollment_id, is_completed)',
  `CREATE TABLE IF NOT EXISTS lessons (
    ${id},
    chapter_id ${ref('chapters')},
    section_number integer NOT NULL,
    lesson_number integer NOT NULL,
    title text NOT NULL,
    focus_area text NOT NULL,
    lesson_archetype varchar(40) NOT NULL DEFAULT 'MIXED_PRACTICE',
    micro_topic text NOT NULL DEFAULT '',
    target_vocab_json jsonb NOT NULL DEFAULT '[]'::jsonb,
    cache_schema_version integer NOT NULL DEFAULT 1,
    exercises_json jsonb,
    is_completed boolean NOT NULL DEFAULT false,
    best_accuracy integer NOT NULL DEFAULT 0,
    completed_at timestamptz
  )`,
  'CREATE UNIQUE INDEX IF NOT EXISTS uq_lesson_chapter_num ON lessons (chapter_id, lesson_number)',
  `CREATE TABLE IF NOT EXISTS lesson_cache (
    ${id},
    cache_schema_version integer NOT NULL DEFAULT 1,
    language_code varchar(10) NOT NULL,
    difficulty_tier varchar(20) NOT NULL,
    cefr_band varchar(20) NOT NULL DEFAULT 'Pre-A1',
    chapter_number integer NOT NULL,
    chapter_type varchar(20) NOT NULL,
    lesson_number integer NOT NULL,
    lesson_archetype varchar(40) NOT NULL DEFAULT 'MIXED_PRACTICE',
    exercises_json jsonb NOT NULL,
    ${createdAt}
  )`,
  `CREATE UNIQUE INDEX IF NOT EXISTS uq_lesson_cache_v4_key ON lesson_cache
    (cache_schema_version, language_code, difficulty_tier, cefr_band, chapter_number, chapter_type, lesson_number, lesson_archetype)`,
  `CREATE TABLE IF NOT EXISTS unit_blueprints (
    ${id},
    cache_schema_version integer NOT NULL DEFAULT 4,
    language_code varchar(10) NOT NULL,
    difficulty_tier varchar(20) NOT NULL,
    block_start_chapter integer NOT NULL,
    block_end_chapter integer NOT NULL,
    blueprint_json jsonb NOT NULL,
    ${createdAt}
  )`,
  `CREATE UNIQUE INDEX IF NOT EXISTS uq_unit_blueprint_block ON unit_blueprints
    (cache_schema_version, language_code, difficulty_tier, block_start_chapter)`,
  `CREATE TABLE IF NOT EXISTS difficulty_change_requests (
    ${id},
    user_id ${ref('users')},
    enrollment_id ${ref('user_language_enrollments')},
    language_id ${ref('languages')},
    current_difficulty varchar(20) NOT NULL,
    requested_difficulty varchar(20) NOT NULL,
    current_chapter_at_request integer NOT NULL,
    reason text,
    status varchar(20) NOT NULL DEFAULT 'pending',
    admin_note text,
    reviewed_by ${ref('users', 'SET NULL')},
    reviewed_at timestamptz,
    deleted_at timestamptz,
    ${createdAt}
  )`,
  'CREATE INDEX IF NOT EXISTS idx_diff_requests_status ON difficulty_change_requests (status, created_at)',
  `CREATE TABLE IF NOT EXISTS email_logs (
    ${id},
    user_id ${ref('users')},
    email_type varchar(30) NOT NULL,
    sent_date date NOT NULL,
    status varchar(30) NOT NULL,
    ${createdAt}
  )`,
  'CREATE INDEX IF NOT EXISTS idx_email_logs_dedup ON email_logs (user_id, email_type, sent_date)',
  `CREATE TABLE IF NOT EXISTS support_messages (
    ${id},
    user_id ${ref('users', 'SET NULL')},
    name text NOT NULL,
    email text NOT NULL,
    subject text NOT NULL,
    message text NOT NULL,
    ${createdAt}
  )`,
];

/** Recorded so the retired Kotlin server would treat this database as fully migrated. */
const MIGRATIONS = [
  'v2_clean_slate_001',
  'v3_curriculum_schema_003',
  'v4_curriculum_schema_004',
  'v5_remove_mistakes_and_export_005',
];

export async function ensureSchema(q) {
  await q('SELECT pg_advisory_xact_lock(727001)');
  for (const statement of STATEMENTS) await q(statement);
  await q('INSERT INTO schema_migrations (id) SELECT unnest($1::text[]) ON CONFLICT DO NOTHING', [
    MIGRATIONS,
  ]);

  for (const lang of SUPPORTED_LANGUAGES) {
    await q(
      `INSERT INTO languages (id, code, name, native_name, is_rtl, tts_locale, description)
       VALUES (gen_random_uuid(), $1, $2, $3, $4, $5, $6)
       ON CONFLICT (code) DO UPDATE SET name = EXCLUDED.name, native_name = EXCLUDED.native_name,
         is_rtl = EXCLUDED.is_rtl, tts_locale = EXCLUDED.tts_locale, description = EXCLUDED.description`,
      [lang.code, lang.name, lang.nativeName, lang.isRtl, lang.ttsLocale, lang.description],
    );
  }
}
