import { badRequest } from './errors.js';
import { DIFFICULTIES } from './models.js';
import { object } from './schemaTypes.js';
import { UUID_PATTERN } from './security.js';

const INT32_MAX = 2_147_483_647;

/** Builds a parser for a JSON request body that answers 400 when a field is missing or has the wrong type. */
export function bodyParser(fields) {
  const parse = object(fields);
  return (request) => {
    try {
      return parse(request.body ?? {}, '');
    } catch (error) {
      throw badRequest('invalid_request', error.message);
    }
  };
}

export function requireUuid(value, message) {
  if (!UUID_PATTERN.test(value ?? '')) throw badRequest('invalid_id', message);
  return value;
}

export function toInt(value) {
  const number = /^[+-]?\d+$/.test(value ?? '') ? Number(value) : null;
  return number !== null && Math.abs(number) <= INT32_MAX ? number : null;
}

export function requireDifficulty(raw, message) {
  const difficulty = raw.trim().toLowerCase();
  if (!DIFFICULTIES.includes(difficulty)) throw badRequest('invalid_difficulty', message);
  return difficulty;
}
