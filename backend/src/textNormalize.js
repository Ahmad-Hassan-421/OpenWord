/** Lower-cased letters and digits only, without accents, for comparing sentences. */
export const comparable = (raw) =>
  raw
    .normalize('NFD')
    .replace(/\p{M}+/gu, '')
    .toLowerCase()
    .replace(/[^\p{L}\p{N}\s]/gu, ' ')
    .replace(/\s+/g, ' ')
    .trim();

/** Shortens to a word boundary when that keeps at least half of the allowed length. */
export function trimWordSafe(raw, maxChars) {
  const cleaned = raw.trim().replace(/\s+/g, ' ');
  if (cleaned.length <= maxChars) return cleaned;
  const cut = cleaned.slice(0, maxChars);
  const lastSpace = cut.lastIndexOf(' ');
  return lastSpace >= Math.floor(maxChars / 2) ? cut.slice(0, lastSpace).replace(/[,&•\-:]+$/, '') : cut;
}
