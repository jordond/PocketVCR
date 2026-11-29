/**
 * Lists the `code` of every error body the api and the dashboard's Worker return: `{ "error": {
 * "code", "message" } }`. The dashboard uses the code to tell apart a conflict, a refused publish
 * and a version that does not exist. The app reads only the status, never the code.
 */
export const ErrorCode = {
  BadRequest: 'BAD_REQUEST',
  Unauthorized: 'UNAUTHORIZED',
  /**
   * Sent with a `403`. The api throws none of its own, so there only a framework's `HTTPException`
   * uses it. The dashboard's Worker returns it when the Access session or the origin check fails.
   */
  Forbidden: 'FORBIDDEN',
  NotFound: 'NOT_FOUND',
  /**
   * Sent when the usage counts are no longer collected (`EVENTS_RETIRED`). The app reads
   * the `410`, not this.
   */
  Gone: 'GONE',
  /**
   * Sent when a body is longer than the route accepts. The app reads the `413`, not this.
   */
  PayloadTooLarge: 'PAYLOAD_TOO_LARGE',
  /**
   * Sent when a change was made against a version that is no longer the newest.
   */
  Conflict: 'CONFLICT',
  RateLimited: 'RATE_LIMITED',
  Internal: 'INTERNAL',
} as const
export type ErrorCode = (typeof ErrorCode)[keyof typeof ErrorCode]
