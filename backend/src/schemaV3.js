/** Tables of v3.0.0: avatars, gifts, achievements, leagues and the community. Additive, like schema.js. */
export const V3_STATEMENTS = [
  `ALTER TABLE users
     ADD COLUMN IF NOT EXISTS league_tier integer NOT NULL DEFAULT 0,
     ADD COLUMN IF NOT EXISTS best_league_tier integer NOT NULL DEFAULT 0,
     ADD COLUMN IF NOT EXISTS lessons_completed integer NOT NULL DEFAULT 0`,
  // Which chapter of the stored course a row stands for.
  'ALTER TABLE chapters ADD COLUMN IF NOT EXISTS ladder_number integer',
  `CREATE TABLE IF NOT EXISTS user_avatars (
    user_id uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    avatar_id integer NOT NULL,
    pieces integer NOT NULL DEFAULT 0,
    source varchar(20) NOT NULL,
    unlocked_at timestamptz,
    PRIMARY KEY (user_id, avatar_id)
  )`,
  `CREATE TABLE IF NOT EXISTS user_achievements (
    user_id uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    code varchar(40) NOT NULL,
    unlocked_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, code)
  )`,
  `CREATE TABLE IF NOT EXISTS user_gifts (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    gift_key varchar(80) NOT NULL,
    title text NOT NULL,
    reason text NOT NULL,
    kind varchar(20) NOT NULL,
    amount integer NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    opened_at timestamptz,
    UNIQUE (user_id, gift_key)
  )`,
  `CREATE TABLE IF NOT EXISTS league_groups (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tier integer NOT NULL,
    week_start date NOT NULL,
    member_count integer NOT NULL DEFAULT 0,
    closed_at timestamptz
  )`,
  'CREATE INDEX IF NOT EXISTS idx_league_groups_open ON league_groups (week_start, tier) WHERE closed_at IS NULL',
  `CREATE TABLE IF NOT EXISTS league_members (
    group_id uuid NOT NULL REFERENCES league_groups(id) ON DELETE CASCADE,
    user_id uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    week_start date NOT NULL,
    xp integer NOT NULL DEFAULT 0,
    last_xp_at timestamptz NOT NULL DEFAULT now(),
    final_rank integer,
    outcome varchar(12),
    is_seen boolean NOT NULL DEFAULT false,
    PRIMARY KEY (user_id, week_start)
  )`,
  'CREATE INDEX IF NOT EXISTS idx_league_members_group ON league_members (group_id)',
  `CREATE TABLE IF NOT EXISTS posts (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    body text NOT NULL,
    attachment jsonb,
    like_count integer NOT NULL DEFAULT 0,
    is_hidden boolean NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL DEFAULT now(),
    deleted_at timestamptz
  )`,
  'CREATE INDEX IF NOT EXISTS idx_posts_feed ON posts (created_at DESC, id DESC) WHERE deleted_at IS NULL',
  'CREATE INDEX IF NOT EXISTS idx_posts_user ON posts (user_id)',
  `CREATE TABLE IF NOT EXISTS post_likes (
    post_id uuid NOT NULL REFERENCES posts(id) ON DELETE CASCADE,
    user_id uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    PRIMARY KEY (post_id, user_id)
  )`,
  `CREATE TABLE IF NOT EXISTS post_reports (
    post_id uuid NOT NULL REFERENCES posts(id) ON DELETE CASCADE,
    user_id uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    reason varchar(20) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (post_id, user_id)
  )`,
  `CREATE TABLE IF NOT EXISTS user_blocks (
    user_id uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    blocked_user_id uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, blocked_user_id)
  )`,
  `CREATE TABLE IF NOT EXISTS archived_progress_v2 (
    enrollment_id uuid NOT NULL REFERENCES user_language_enrollments(id) ON DELETE CASCADE,
    chapter_number integer NOT NULL,
    chapter_title text NOT NULL,
    lesson_number integer NOT NULL,
    lesson_title text NOT NULL,
    best_accuracy integer NOT NULL,
    completed_at timestamptz,
    PRIMARY KEY (enrollment_id, chapter_number, lesson_number)
  )`,
  `CREATE TABLE IF NOT EXISTS archived_enrollments_v2 (
    enrollment_id uuid PRIMARY KEY REFERENCES user_language_enrollments(id) ON DELETE CASCADE,
    current_chapter_number integer NOT NULL,
    current_lesson_number integer NOT NULL,
    total_chapters_unlocked integer NOT NULL,
    introduced_vocab_json jsonb NOT NULL
  )`,
];

const RESET_ID = 'v3_course_reset_006';

/**
 * Runs once. v3 replaces the whole course, so everyone starts again at Chapter 1, Lesson 1. XP, streaks
 * and accounts are kept, and what was finished before is copied to `archived_*_v2` first.
 */
export async function resetCourseOnce(q, course) {
  const [isDone] = await q('SELECT 1 FROM schema_migrations WHERE id = $1', [RESET_ID]);
  if (isDone) return;
  await q(`INSERT INTO archived_enrollments_v2
    SELECT id, current_chapter_number, current_lesson_number, total_chapters_unlocked, introduced_vocab_json
    FROM user_language_enrollments ON CONFLICT DO NOTHING`);
  await q(`INSERT INTO archived_progress_v2
    SELECT c.enrollment_id, c.chapter_number, c.title, l.lesson_number, l.title, l.best_accuracy, l.completed_at
    FROM lessons l JOIN chapters c ON c.id = l.chapter_id WHERE l.is_completed ON CONFLICT DO NOTHING`);
  await q(`UPDATE users u SET lessons_completed = done.count FROM (
      SELECT e.user_id, COUNT(*)::int AS count FROM archived_progress_v2 p
        JOIN user_language_enrollments e ON e.id = p.enrollment_id GROUP BY e.user_id
    ) AS done WHERE done.user_id = u.id`);
  await q('DELETE FROM chapters');
  await q('DROP TABLE IF EXISTS lesson_cache, unit_blueprints');
  await q(`UPDATE user_language_enrollments SET current_chapter_number = 1, current_lesson_number = 1,
    introduced_vocab_json = '[]'::jsonb`);
  await course.fillEmptyEnrollments(q);
  await q(`INSERT INTO user_gifts (user_id, gift_key, title, reason, kind, amount)
    SELECT id, 'welcome_v3', 'Welcome to the new OpenWord', 'A head start for your first puzzle', 'pieces', 3
    FROM users WHERE onboarding_completed ON CONFLICT DO NOTHING`);
  await q('INSERT INTO schema_migrations (id) VALUES ($1)', [RESET_ID]);
}
