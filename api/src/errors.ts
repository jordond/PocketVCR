import { type AdminProblem, ErrorCode } from '@pocketvcr/shared'
import type { ContentfulStatusCode } from 'hono/utils/http-status'

export { ErrorCode }

type ErrorBody = { error: { code: ErrorCode; message: string; problems?: AdminProblem[] } }

/**
 * An error a route throws on purpose. The error handler answers it with its own status and code,
 * and with `problems` beside the message when it has them.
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
 * The house error body, `{ "error": { "code", "message" } }`, with `problems` only when given, so
 * every other error reads as it always has.
 */
export const errorBody = (code: ErrorCode, message: string, problems?: AdminProblem[]): ErrorBody => ({
  error: problems === undefined ? { code, message } : { code, message, problems },
})
