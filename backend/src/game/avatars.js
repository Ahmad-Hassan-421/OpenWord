/** Pieces that make one avatar. A learner gets one for every lesson they finish for the first time. */
export const PIECES_PER_AVATAR = 9;

const STARTERS = [
  [1, 'Atlas Explorer', 'common'],
  [2, 'Atlas Scholar', 'common'],
  [3, 'Atlas Synth Audio', 'common'],
];

/** In the order in which the puzzles are handed out. */
const PUZZLES = [
  [4, 'Atlas Alchemist', 'common'],
  [10, 'Mochi Shiba', 'common'],
  [19, 'Tariq Cartographer', 'common'],
  [28, 'Orbit V2 Bot', 'common'],
  [5, 'Atlas Sky Captain', 'common'],
  [11, 'Pebble Gecko', 'common'],
  [20, 'Sora Photographer', 'common'],
  [29, 'Voxel Holo Cube', 'common'],
  [12, 'Bramble Hedgehog', 'common'],
  [21, 'Elena Botanist', 'common'],
  [22, 'Kofi Producer', 'common'],
  [6, 'Atlas Deep Diver', 'uncommon'],
  [13, 'Misty Alpaca', 'uncommon'],
  [23, 'Mei Calligrapher', 'uncommon'],
  [30, 'Kestrel Solar Bird', 'uncommon'],
  [7, 'Atlas Detective', 'uncommon'],
  [14, 'Boba Capybara', 'uncommon'],
  [24, 'Lukas Tinkerer', 'uncommon'],
  [31, 'Nebula Dome Bot', 'uncommon'],
  [15, 'Puddle Rain Frog', 'uncommon'],
  [25, 'Nadia Astronomer', 'uncommon'],
  [32, 'Volt Plasma Cat', 'uncommon'],
  [16, 'Saffron Red Panda', 'uncommon'],
  [26, 'Mateo Marine', 'uncommon'],
  [8, 'Atlas Mech Pilot', 'rare'],
  [27, 'Freya Storyteller', 'rare'],
  [9, 'Atlas Astral', 'rare'],
];

/** `[id, name, rarity, tier]`: given for reaching that league for the first time. */
const LEAGUE_GIFTS = [
  [17, 'Glacier Seal', 'rare', 1],
  [18, 'Nyx Crescent Lynx', 'rare', 2],
  [33, 'Lumen Sprite', 'rare', 3],
  [34, 'Pulse Cassette Bot', 'rare', 4],
  [35, 'Quasar Saturn Orb', 'epic', 5],
  [36, 'Cipher Sentinel', 'epic', 6],
];

/** `[id, name, rarity, days]`: given for a streak of that many days. */
const STREAK_GIFTS = [
  [37, 'Atlas Sovereign', 'rare', 7],
  [38, 'Jade Scroll Dragon', 'rare', 14],
  [39, 'Solaris Griffin', 'epic', 21],
  [40, 'Kitsune Nine-Star', 'epic', 30],
  [41, 'Aegis Obsidian', 'epic', 45],
  [42, 'Zephyr Phoenix', 'epic', 60],
  [43, 'Vesper Owl Sage', 'legendary', 75],
  [44, 'Glacius Prism Stag', 'legendary', 90],
  [45, 'Atlas Celestial', 'legendary', 100],
];

const entry =
  (unlock) =>
  ([id, name, rarity, goal = null]) => ({ id, name, rarity, unlock, goal });

export const AVATARS = [
  ...STARTERS.map(entry('starter')),
  ...PUZZLES.map(entry('puzzle')),
  ...LEAGUE_GIFTS.map(entry('league')),
  ...STREAK_GIFTS.map(entry('streak')),
];
const BY_ID = new Map(AVATARS.map((it) => [it.id, it]));
const PUZZLE_IDS = PUZZLES.map(([id]) => id);

export const findAvatar = (id) => BY_ID.get(id) ?? null;
export const avatarForLeague = (tier) => LEAGUE_GIFTS.find((it) => it[3] === tier)?.[0] ?? null;
export const avatarsForStreak = (days) => STREAK_GIFTS.filter((it) => it[3] <= days).map(([id]) => id);

/** Gives finished avatars and returns the ids that the learner did not have yet. */
export async function grantAvatars(q, userId, ids, source) {
  if (ids.length === 0) return [];
  const rows = await q(
    `INSERT INTO user_avatars (user_id, avatar_id, pieces, source, unlocked_at)
     SELECT $1, id, $3, $4, now() FROM unnest($2::int[]) AS id
     ON CONFLICT (user_id, avatar_id) DO UPDATE SET pieces = $3, source = $4, unlocked_at = now()
       WHERE user_avatars.unlocked_at IS NULL
     RETURNING avatar_id`,
    [userId, ids, PIECES_PER_AVATAR, source],
  );
  return rows.map((it) => it.avatar_id);
}

/** Adds pieces to the puzzle in progress, starting the next one when it is full. */
export async function addPuzzlePieces(q, userId, count) {
  const rows = await q('SELECT avatar_id, pieces, unlocked_at FROM user_avatars WHERE user_id = $1', [
    userId,
  ]);
  const owned = new Map(rows.map((it) => [it.avatar_id, it]));
  const unlocked = [];
  let left = count;
  let last = null;

  for (const id of PUZZLE_IDS) {
    if (left === 0) break;
    const row = owned.get(id);
    if (row?.unlocked_at) continue;
    const before = row?.pieces ?? 0;
    const pieces = Math.min(before + left, PIECES_PER_AVATAR);
    const isFull = pieces === PIECES_PER_AVATAR;
    left -= pieces - before;
    await q(
      `INSERT INTO user_avatars (user_id, avatar_id, pieces, source, unlocked_at)
       VALUES ($1, $2, $3, 'puzzle', CASE WHEN $4 THEN now() END)
       ON CONFLICT (user_id, avatar_id) DO UPDATE SET pieces = EXCLUDED.pieces, unlocked_at = EXCLUDED.unlocked_at`,
      [userId, id, pieces, isFull],
    );
    if (isFull) unlocked.push(id);
    last = { avatarId: id, name: findAvatar(id).name, piecesBefore: before, pieces, isComplete: isFull };
  }
  return { puzzle: last, unlocked };
}

/** Every avatar with the learner's progress towards it. */
export async function avatarCollection(db, userId) {
  const rows = await db.query('SELECT avatar_id, pieces, unlocked_at FROM user_avatars WHERE user_id = $1', [
    userId,
  ]);
  const owned = new Map(rows.map((it) => [it.avatar_id, it]));
  const avatars = AVATARS.map((avatar) => {
    const row = owned.get(avatar.id);
    const isUnlocked = avatar.unlock === 'starter' || row?.unlocked_at != null;
    return { ...avatar, pieces: isUnlocked ? PIECES_PER_AVATAR : (row?.pieces ?? 0), isUnlocked };
  });
  const current = avatars.find((it) => it.unlock === 'puzzle' && !it.isUnlocked);
  return { piecesPerAvatar: PIECES_PER_AVATAR, currentPuzzleId: current?.id ?? null, avatars };
}

export async function ownsAvatar(db, userId, id) {
  const avatar = findAvatar(id);
  if (!avatar) return false;
  if (avatar.unlock === 'starter') return true;
  const row = await db.one(
    'SELECT 1 FROM user_avatars WHERE user_id = $1 AND avatar_id = $2 AND unlocked_at IS NOT NULL',
    [userId, id],
  );
  return row !== null;
}
