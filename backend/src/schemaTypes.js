/**
 * Small parsers for untrusted JSON (request bodies and AI output). Each takes a raw value and
 * returns a clean one or throws a TypeError; `null` and missing values both mean "use the default".
 */
const orDefault = (parse, fallback) => (value, path) => {
  if (value != null) return parse(value, path);
  if (fallback === undefined) throw new TypeError(`Missing field: ${path}`);
  return fallback;
};

const wrongType = (path, expected) => new TypeError(`Field ${path} must be ${expected}`);

export const text = (fallback) =>
  orDefault((value, path) => {
    if (typeof value === 'object') throw wrongType(path, 'text');
    return String(value);
  }, fallback);

export const integer = (fallback) =>
  orDefault((value, path) => {
    const number = typeof value === 'string' && value.trim() ? Number(value) : value;
    if (!Number.isInteger(number)) throw wrongType(path, 'a whole number');
    return number;
  }, fallback);

export const flag = (fallback) =>
  orDefault((value, path) => {
    if (value === true || value === 'true') return true;
    if (value === false || value === 'false') return false;
    throw wrongType(path, 'true or false');
  }, fallback);

/** Missing lists are empty, and `null` entries are dropped. */
export const list = (item) =>
  orDefault((value, path) => {
    if (!Array.isArray(value)) throw wrongType(path, 'a list');
    return value.filter((it) => it != null).map((it, index) => item(it, `${path}[${index}]`));
  }, []);

export const object = (fields, fallback) =>
  orDefault((value, path) => {
    if (typeof value !== 'object' || Array.isArray(value)) throw wrongType(path, 'an object');
    return Object.fromEntries(
      Object.entries(fields).map(([key, parse]) => [key, parse(value[key], path ? `${path}.${key}` : key)]),
    );
  }, fallback);

/** Returns null instead of throwing when the value does not fit. */
export function tryParse(parse, value) {
  try {
    return parse(value ?? undefined, '');
  } catch {
    return null;
  }
}
