# Caching Policy (SDPRG 01.08)

| Data Type | Layer | Strategy | TTL / Limit | Invalidation |
|---|---|---|---|---|
| Lesson packs (10 chapters) | Android `filesDir/lesson_packs` | Cache-first (gzipped JSON) | Max 6 packs (LRU), versioned `v3_` | Replaced on course version bump |
| Session snapshot (user, enrollments) | Android `EncryptedSharedPreferences` | Stale-while-revalidate | Refreshed on launch & mutation | Cleared on logout / 401 |
| Avatar images (built-in `.webp`) | HTTP + Coil memory/disk | Cache-first | HTTP `max-age=604800`, 32 MB disk / 20% RAM | Immutable versioned URLs (`max-age=31536000` for uploads) |
| GitHub latest release check | Backend memory | TTL cache | 5 minutes | Auto-expires |
| Daily progress quests | Android local prefs | Local source of truth | Keyed per `userId` + learner date | Updated on lesson save |

No auth tokens or passwords are stored in plain caches. Sensitive local state is wiped on logout.
