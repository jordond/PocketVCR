import type { ContentfulStatusCode } from 'hono/utils/http-status'

/** The `code` of every error body the api answers with: `{ "error": { "code", "message" } }`. */
export const ErrorCode = {
  BadRequest: 'BAD_REQUEST',
  Unauthorized: 'UNAUTHORIZED',
  NotFound: 'NOT_FOUND',
  /** A change made against a version that is no longer the newest. */
  Conflict: 'CONFLICT',
  RateLimited: 'RATE_LIMITED',
  Internal: 'INTERNAL',
} as const
export type ErrorCode = (typeof ErrorCode)[keyof typeof ErrorCode]

export type ErrorBody = { error: { code: ErrorCode; message: string } }

/** An error a route throws on purpose. The error handler answers it with its own status and code. */
export class AppError extends Error {
  constructor(
    readonly code: ErrorCode,
    message: string,
    readonly status: ContentfulStatusCode,
  ) {
    super(message)
    this.name = 'AppError'
  }
}

export const errorBody = (code: ErrorCode, message: string): ErrorBody => ({ error: { code, message } })
