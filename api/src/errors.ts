import { type AdminProblem, ErrorCode } from '@pocketvcr/shared'
import type { ContentfulStatusCode } from 'hono/utils/http-status'

export { ErrorCode }

type ErrorBody = { error: { code: ErrorCode; message: string; problems?: AdminProblem[] } }

/**
 * Thrown by a route on purpose. The error handler answers it with its own status and code, and adds
 * `problems` beside the message when it has them.
 */
export class AppError extends Error {
  constructor(
    readonly code: ErrorCode,
    message: string,
    readonly status: ContentfulStatusCode,
    readonly problems?: AdminProblem[],
  ) {
    super(message)
    this.name = 'AppError'
  }
}

/**
 * Builds the house error body, `{ "error": { "code", "message" } }`. Adds `problems` only when
 * given, so every other error keeps its shape.
 */
export const errorBody = (code: ErrorCode, message: string, problems?: AdminProblem[]): ErrorBody => ({
  error: problems === undefined ? { code, message } : { code, message, problems },
})
