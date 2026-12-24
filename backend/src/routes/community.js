import { OpenWordError, badRequest, forbidden, notFound } from '../errors.js';
import { awardAchievements, findAchievement } from '../game/achievements.js';
import { findAvatar, ownsAvatar } from '../game/avatars.js';
import { LEAGUES } from '../game/leagues.js';
import { bodyParser, requireUuid, toInt } from '../requests.js';
import { text } from '../schemaTypes.js';
import { clamp } from '../util.js';

const MAX_POST_LENGTH = 280;
const MAX_POSTS_PER_HOUR = 10;
/** A post reported by this many different learners is hidden until an admin looks at it. */
const REPORTS_TO_HIDE = 3;
const LINK = /https?:\/\/|www\.|\b[\w-]+\.(?:com|net|org|io|ru|xyz|link|app|me|shop)\b/i;
const REASONS = new Set(['spam', 'abuse', 'inappropriate', 'other']);

const parsePost = bodyParser({ body: text(''), attachmentKind: text(null), attachmentValue: text(null) });
const parseReport = bodyParser({ reason: text('other') });

const POST_SELECT = `
  SELECT p.id, p.body, p.attachment, p.like_count, p.created_at, p.user_id, u.username, u.display_name,
    u.avatar_url, u.league_tier, u.current_streak,
    EXISTS (SELECT 1 FROM post_likes l WHERE l.post_id = p.id AND l.user_id = $1) AS is_liked
  FROM posts p JOIN users u ON u.id = p.user_id`;
const VISIBLE = `p.deleted_at IS NULL AND NOT p.is_hidden AND u.deleted_at IS NULL
  AND NOT EXISTS (SELECT 1 FROM user_blocks b WHERE b.user_id = $1 AND b.blocked_user_id = p.user_id)`;

const toPost = (userId) => (row) => ({
  id: row.id,
  body: row.body,
  attachment: row.attachment,
  likeCount: row.like_count,
  isLiked: row.is_liked,
  isMine: row.user_id === userId,
  createdAt: row.created_at,
  username: row.username,
  displayName: row.display_name,
  avatarUrl: row.avatar_url,
  leagueTier: row.league_tier,
  leagueName: LEAGUES[row.league_tier].name,
  streak: row.current_streak,
});

export function communityRoutes(app, { db, session }) {
  /** Only what the learner really has can be shown off. The server writes the text of the card. */
  async function buildAttachment(userId, kind, value) {
    if (!kind) return null;
    const user = await db.one('SELECT league_tier, current_streak, total_xp FROM users WHERE id = $1', [
      userId,
    ]);
    switch (kind) {
      case 'achievement': {
        const achievement = findAchievement(value);
        const owned = await db.one('SELECT 1 FROM user_achievements WHERE user_id = $1 AND code = $2', [
          userId,
          value,
        ]);
        if (!achievement || !owned) break;
        const { code, title, description, rarity } = achievement;
        return { kind, value: code, title, subtitle: description, rarity };
      }
      case 'avatar': {
        const id = toInt(value);
        if (!(await ownsAvatar(db, userId, id))) break;
        const { name, rarity } = findAvatar(id);
        return { kind, value: String(id), title: name, subtitle: 'New in my collection', rarity };
      }
      case 'league': {
        const tier = user.league_tier;
        const title = `${LEAGUES[tier].name} League`;
        return { kind, value: String(tier), title, subtitle: 'My current league', rarity: 'rare' };
      }
      case 'streak': {
        if (user.current_streak < 1) break;
        const days = user.current_streak;
        const title = `${days}-day streak`;
        return { kind, value: String(days), title, subtitle: 'Learning every day', rarity: 'uncommon' };
      }
      default:
    }
    throw forbidden('not_owned', 'You can only share things that you have earned.');
  }

  const requirePost = async (request) => {
    const postId = requireUuid(request.params.postId, 'Invalid post');
    const post = await db.one('SELECT id, user_id FROM posts WHERE id = $1 AND deleted_at IS NULL', [postId]);
    if (!post) throw notFound('This post is no longer available.', 'post_not_found');
    return post;
  };

  app.get('/api/community/posts', session, async (request) => {
    const limit = clamp(toInt(request.query.limit) ?? 20, 1, 50);
    const before = request.query.before ? requireUuid(request.query.before, 'Invalid page') : null;
    const rows = await db.query(
      `${POST_SELECT} WHERE ${VISIBLE}
         AND ($2::uuid IS NULL OR (p.created_at, p.id) < (SELECT created_at, id FROM posts WHERE id = $2))
       ORDER BY p.created_at DESC, p.id DESC LIMIT $3`,
      [request.userId, before, limit + 1],
    );
    const posts = rows.slice(0, limit).map(toPost(request.userId));
    return { posts, nextBefore: rows.length > limit ? posts.at(-1).id : null };
  });

  app.post('/api/community/posts', session, async (request, reply) => {
    const { userId } = request;
    const input = parsePost(request);
    const body = input.body
      .replace(/\r/g, '')
      .replace(/\n{3,}/g, '\n\n')
      .trim();
    if (body.length > MAX_POST_LENGTH) {
      throw badRequest('post_too_long', `Posts can have up to ${MAX_POST_LENGTH} characters.`);
    }
    if (!body && !input.attachmentKind)
      throw badRequest('empty_post', 'Write something or add an achievement.');
    if (LINK.test(body)) throw badRequest('links_not_allowed', 'Links are not allowed in posts.');
    const attachment = await buildAttachment(userId, input.attachmentKind, input.attachmentValue);

    const { count } = await db.one(
      `SELECT COUNT(*) AS count FROM posts WHERE user_id = $1 AND created_at > now() - interval '1 hour'`,
      [userId],
    );
    if (count >= MAX_POSTS_PER_HOUR) {
      throw new OpenWordError(429, 'too_many_posts', 'You have posted a lot. Please take a short break.');
    }
    const { id, achievements } = await db.tx(async (q) => {
      const [post] = await q(
        'INSERT INTO posts (user_id, body, attachment) VALUES ($1, $2, $3) RETURNING id',
        [userId, body, attachment && JSON.stringify(attachment)],
      );
      return { id: post.id, achievements: await awardAchievements(q, userId) };
    });
    const row = await db.one(`${POST_SELECT} WHERE p.id = $2`, [userId, id]);
    reply.code(201);
    return { post: toPost(userId)(row), achievements };
  });

  app.delete('/api/community/posts/:postId', session, async (request) => {
    const post = await requirePost(request);
    if (post.user_id !== request.userId && !request.isAdmin) {
      throw forbidden('not_your_post', 'You can only delete your own posts.');
    }
    await db.query('UPDATE posts SET deleted_at = now() WHERE id = $1', [post.id]);
    return { success: true, message: 'Post deleted.' };
  });

  const setLike = (isLiked) => async (request) => {
    const post = await requirePost(request);
    const likeCount = await db.tx(async (q) => {
      const changed = await q(
        isLiked
          ? 'INSERT INTO post_likes (post_id, user_id) VALUES ($1, $2) ON CONFLICT DO NOTHING RETURNING post_id'
          : 'DELETE FROM post_likes WHERE post_id = $1 AND user_id = $2 RETURNING post_id',
        [post.id, request.userId],
      );
      const step = changed.length === 0 ? 0 : isLiked ? 1 : -1;
      const [row] = await q(
        'UPDATE posts SET like_count = like_count + $2 WHERE id = $1 RETURNING like_count',
        [post.id, step],
      );
      return row.like_count;
    });
    return { isLiked, likeCount };
  };
  app.post('/api/community/posts/:postId/like', session, setLike(true));
  app.delete('/api/community/posts/:postId/like', session, setLike(false));

  app.post('/api/community/posts/:postId/report', session, async (request) => {
    const post = await requirePost(request);
    const { reason } = parseReport(request);
    await db.tx(async (q) => {
      await q(
        `INSERT INTO post_reports (post_id, user_id, reason) VALUES ($1, $2, $3) ON CONFLICT DO NOTHING`,
        [post.id, request.userId, REASONS.has(reason) ? reason : 'other'],
      );
      await q(
        `UPDATE posts SET is_hidden = true
         WHERE id = $1 AND (SELECT COUNT(*) FROM post_reports WHERE post_id = $1) >= $2`,
        [post.id, REPORTS_TO_HIDE],
      );
    });
    return { success: true, message: 'Thank you. We will look at this post.' };
  });

  /** Hides everything a learner posts from the person who blocked them. */
  app.post('/api/community/blocks/:username', session, async (request) => {
    const rows = await db.query(
      `INSERT INTO user_blocks (user_id, blocked_user_id)
       SELECT $1, id FROM users WHERE LOWER(username) = LOWER($2) AND id <> $1
       ON CONFLICT (user_id, blocked_user_id) DO UPDATE SET created_at = now() RETURNING blocked_user_id`,
      [request.userId, request.params.username],
    );
    if (rows.length === 0) throw notFound('This learner was not found.', 'player_not_found');
    return { success: true, message: 'You will no longer see their posts.' };
  });
}
