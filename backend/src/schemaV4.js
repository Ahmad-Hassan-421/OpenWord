/**
 * Additive schema migration for SDPRG compliance (v3.1.0):
 * - audit logs (05.17)
 * - rotating refresh sessions / device management (05.08, 05.20, 05.21)
 * - idempotency keys (03.18)
 * - failed login attempt tracking / brute-force protection (05.16)
 * - notification preferences & unsubscribe state (07.06, 07.07)
 * - consent history (06.09)
 * - in-app notification center (07.12)
 * - email suppression list for bounces/complaints (07.11)
 * - performance indexes (01.09)
 */
export const V4_STATEMENTS = [
  `CREATE TABLE IF NOT EXISTS audit_logs (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_user_id uuid REFERENCES users(id) ON DELETE SET NULL,
    action varchar(64) NOT NULL,
    target_type varchar(40),
    target_id text,
    outcome varchar(20) NOT NULL DEFAULT 'success',
    ip_address varchar(64),
    user_agent varchar(200),
    request_id varchar(64),
    metadata_json jsonb NOT NULL DEFAULT '{}'::jsonb,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
  )`,
  'CREATE INDEX IF NOT EXISTS idx_audit_logs_created ON audit_logs (created_at DESC)',
  'CREATE INDEX IF NOT EXISTS idx_audit_logs_actor ON audit_logs (actor_user_id, created_at DESC)',

  `CREATE TABLE IF NOT EXISTS user_sessions (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_family uuid NOT NULL,
    refresh_token_hash varchar(64) NOT NULL,
    device_label varchar(120) NOT NULL DEFAULT 'Android device',
    platform varchar(20) NOT NULL DEFAULT 'android',
    ip_address varchar(64),
    last_active_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at timestamptz NOT NULL,
    revoked_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
  )`,
  'CREATE UNIQUE INDEX IF NOT EXISTS idx_user_sessions_refresh_hash ON user_sessions (refresh_token_hash)',
  'CREATE INDEX IF NOT EXISTS idx_user_sessions_user ON user_sessions (user_id, revoked_at)',
  'CREATE INDEX IF NOT EXISTS idx_user_sessions_family ON user_sessions (token_family)',

  `CREATE TABLE IF NOT EXISTS idempotency_keys (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid REFERENCES users(id) ON DELETE CASCADE,
    idempotency_key varchar(128) NOT NULL,
    route varchar(120) NOT NULL,
    status_code integer NOT NULL,
    response_body jsonb,
    expires_at timestamptz NOT NULL,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (user_id, idempotency_key, route)
  )`,
  'CREATE INDEX IF NOT EXISTS idx_idempotency_expires ON idempotency_keys (expires_at)',

  `CREATE TABLE IF NOT EXISTS login_attempts (
    email text PRIMARY KEY,
    failed_count integer NOT NULL DEFAULT 0,
    locked_until timestamptz,
    last_failed_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
  )`,

  `CREATE TABLE IF NOT EXISTS notification_preferences (
    user_id uuid PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    streak_emails boolean NOT NULL DEFAULT true,
    streak_pushes boolean NOT NULL DEFAULT true,
    community_pushes boolean NOT NULL DEFAULT true,
    product_emails boolean NOT NULL DEFAULT false,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
  )`,

  `CREATE TABLE IF NOT EXISTS user_consents (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    consent_type varchar(40) NOT NULL,
    version varchar(20) NOT NULL DEFAULT '1.0',
    granted boolean NOT NULL,
    source varchar(40) NOT NULL DEFAULT 'app',
    recorded_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
  )`,
  'CREATE INDEX IF NOT EXISTS idx_user_consents_user_type ON user_consents (user_id, consent_type, recorded_at DESC)',

  `CREATE TABLE IF NOT EXISTS in_app_notifications (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    category varchar(30) NOT NULL DEFAULT 'general',
    title text NOT NULL,
    body text NOT NULL,
    deep_link varchar(120),
    read_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
  )`,
  'CREATE INDEX IF NOT EXISTS idx_in_app_notif_user_created ON in_app_notifications (user_id, created_at DESC)',

  `CREATE TABLE IF NOT EXISTS email_suppressions (
    email text PRIMARY KEY,
    reason varchar(30) NOT NULL,
    source varchar(30) NOT NULL DEFAULT 'webhook',
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
  )`,

  // Additional performance indexes (SDPRG 01.09)
  'CREATE INDEX IF NOT EXISTS idx_email_logs_user_created ON email_logs (user_id, created_at DESC)',
  'CREATE INDEX IF NOT EXISTS idx_support_messages_user ON support_messages (user_id, created_at DESC)',
  'CREATE INDEX IF NOT EXISTS idx_user_gifts_unopened ON user_gifts (user_id) WHERE opened_at IS NULL',
  'CREATE INDEX IF NOT EXISTS idx_league_members_user ON league_members (user_id, week_start DESC)',
  'CREATE INDEX IF NOT EXISTS idx_posts_user_created ON posts (user_id, created_at DESC) WHERE deleted_at IS NULL',
];

export const V4_MIGRATION_ID = 'v4_sdprg_compliance_007';
