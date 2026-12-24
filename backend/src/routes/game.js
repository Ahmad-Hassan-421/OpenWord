import { readFile } from 'node:fs/promises';
import { badRequest, forbidden, notFound } from '../errors.js';
import { achievementList, awardAchievements, earnedAchievements } from '../game/achievements.js';
import { AVATARS, avatarCollection, ownsAvatar } from '../game/avatars.js';
import { LEAGUES, leagueStatus, markResultSeen, settleLeagues } from '../game/leagues.js';
import { openGift, unopenedGifts } from '../game/rewards.js';
import { accountSnapshot } from '../learners.js';
import { bodyParser, requireUuid } from '../requests.js';
import { integer, text } from '../schemaTypes.js';
import { replaceAvatar } from '../services/avatars.js';

/** Twelve choices of the avatar editor, such as `3-0-1-4-2-0-0-5-1-0-2-6`. The app draws them. */
const CUSTOM_AVATAR = /^\d{1,2}(-\d{1,2}){11}$/;
const ASSETS = new URL('../../assets/avatars/', import.meta.url);

const parseAvatar = bodyParser({ avatarId: integer(null), custom: text(null) });

export function gameRoutes(app, { config, db, avatars, session }) {
  /** Public pictures. Apps that cannot draw an edited avatar get the standard explorer instead. */
  async function sendAvatar(reply, id) {
    if (!AVATARS.some((it) => it.id === id)) throw notFound('Avatar not found');
    const image = await readFile(new URL(`${id}.webp`, ASSETS));
    return reply.header('cache-control', 'public, max-age=604800').type('image/webp').send(image);
  }
  app.get('/avatars/:file', (request, reply) =>
    sendAvatar(reply, Number(/^(\d{1,2})\.webp$/.exec(request.params.file)?.[1])),
  );
  app.get('/avatars/custom/:file', (request, reply) => sendAvatar(reply, 1));

  app.get('/api/avatars', session, (request) => avatarCollection(db, request.userId));

  app.put('/api/avatars/current', session, async (request) => {
    const { avatarId, custom } = parseAvatar(request);
    let path;
    if (custom !== null) {
      if (!CUSTOM_AVATAR.test(custom)) throw badRequest('invalid_avatar', 'This avatar cannot be saved.');
      path = `custom/${custom}.webp`;
    } else {
      if (!(await ownsAvatar(db, request.userId, avatarId))) {
        throw forbidden('avatar_locked', 'You have not unlocked this avatar yet.');
      }
      path = `${avatarId}.webp`;
    }
    const publicUrl = `${config.publicUrl}/avatars/${path}`;
    await avatars.deleteQuietly(await replaceAvatar(db, request.userId, { publicUrl }));
    return accountSnapshot(db, request.userId);
  });

  app.get('/api/gifts', session, (request) => unopenedGifts(db, request.userId));

  app.post('/api/gifts/:giftId/open', session, async (request) => {
    const giftId = requireUuid(request.params.giftId, 'Invalid gift');
    const opened = await openGift(db, request.userId, giftId);
    if (!opened) throw notFound('This gift was already opened.', 'gift_not_found');
    return opened;
  });

  app.get('/api/achievements', session, async (request) => {
    await db.tx((q) => awardAchievements(q, request.userId));
    return achievementList(db, request.userId);
  });

  app.get('/api/league', session, async (request) => {
    await settleLeagues(db);
    return leagueStatus(db, request.userId);
  });
  app.post('/api/league/result-seen', session, async (request) => {
    await markResultSeen(db, request.userId);
    return { success: true, message: 'Saved.' };
  });

  /** What any learner may see about another one. No email address and no internal id. */
  app.get('/api/players/:username', session, async (request) => {
    const username = String(request.params.username).toLowerCase();
    const player = await db.one(
      `SELECT id, username, display_name, avatar_url, total_xp, current_streak, longest_streak,
         league_tier, best_league_tier, lessons_completed, created_at
       FROM users WHERE LOWER(username) = $1 AND deleted_at IS NULL AND onboarding_completed`,
      [username],
    );
    if (!player) throw notFound('This learner was not found.', 'player_not_found');
    const [achievements, languages, collection] = await Promise.all([
      earnedAchievements(db, player.id),
      db.query(
        `SELECT l.code, l.name, e.difficulty, e.current_chapter_number AS "chapterNumber", e.language_xp AS xp
         FROM user_language_enrollments e JOIN languages l ON l.id = e.language_id
         WHERE e.user_id = $1 ORDER BY e.language_xp DESC`,
        [player.id],
      ),
      avatarCollection(db, player.id),
    ]);
    return {
      username: player.username,
      displayName: player.display_name,
      avatarUrl: player.avatar_url,
      totalXp: player.total_xp,
      currentStreak: player.current_streak,
      longestStreak: player.longest_streak,
      lessonsCompleted: player.lessons_completed,
      leagueTier: player.league_tier,
      leagueName: LEAGUES[player.league_tier].name,
      bestLeagueTier: player.best_league_tier,
      joinedAt: player.created_at,
      achievements,
      languages,
      avatarIds: collection.avatars.filter((it) => it.isUnlocked).map((it) => it.id),
    };
  });
}
