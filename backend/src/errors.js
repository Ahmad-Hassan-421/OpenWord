/** Error with a client-facing code and message, serialised by the app's error handler. */
export class OpenWordError extends Error {
  constructor(status, code, message, { retryAfterSeconds = null, nextRefillAt = null, details = null } = {}) {
    super(message);
    this.status = status;
    this.code = code;
    this.retryAfterSeconds = retryAfterSeconds;
    this.nextRefillAt = nextRefillAt;
    this.details = details;
  }
}

export const badRequest = (code, message, details = null) =>
  new OpenWordError(400, code, message, { details });
export const unauthorized = (code, message) => new OpenWordError(401, code, message);
export const forbidden = (code, message) => new OpenWordError(403, code, message);
export const notFound = (message, code = 'not_found') => new OpenWordError(404, code, message);
export const conflict = (code, message) => new OpenWordError(409, code, message);

export const errorBody = ({
  code,
  message,
  retryAfterSeconds = null,
  nextRefillAt = null,
  requestId = null,
  details = null,
}) => ({
  success: false,
  code,
  error: code,
  message,
  retryAfterSeconds,
  nextRefillAt,
  ...(requestId ? { requestId } : {}),
  ...(details ? { details } : {}),
});
