/**
 * The `code` of every error body the api and the dashboard's Worker answer with:
 * `{ "error": { "code", "message" } }`. The dashboard tells a conflict, a refused publish and a
 * version that does not exist apart by it. The app reads only the status, never the code.
 */
export const ErrorCode = {
  BadRequest: 'BAD_REQUEST',
  Unauthorized: 'UNAUTHORIZED',
  /**
   * A `403`. The api throws none of its own, so there only a framework's `HTTPException` gets it.
   * The dashboard's Worker answers with it when the Access session or the origin does not pass.
   */
  Forbidden: 'FORBIDDEN',
  NotFound: 'NOT_FOUND',
  /**
   * The usage counts are no longer collected (`EVENTS_RETIRED`). The app reads the `410`, not this.
   */
  Gone: 'GONE',
  /**
   * A body longer than the route takes. The app reads the `413`, not this.
   */
  PayloadTooLarge: 'PAYLOAD_TOO_LARGE',
  /**
   * A change made against a version that is no longer the newest.
   */
  Conflict: 'CONFLICT',
  RateLimited: 'RATE_LIMITED',
  Internal: 'INTERNAL',
} as const
export type ErrorCode = (typeof ErrorCode)[keyof typeof ErrorCode]
