import type { Context } from 'hono'
import type { ContentfulStatusCode } from 'hono/utils/http-status'
import type { AdminWorkerEnv } from './env'

/** The codes of the errors this Worker answers itself, in the api's shape: `{ error: { code, message } }`. */
export const ErrorCode = {
  BadRequest: 'BAD_REQUEST',
  Unauthorized: 'UNAUTHORIZED',
  Forbidden: 'FORBIDDEN',
  NotFound: 'NOT_FOUND',
  Internal: 'INTERNAL',
} as const
export type ErrorCode = (typeof ErrorCode)[keyof typeof ErrorCode]

export const refuse = (c: Context<AdminWorkerEnv>, code: ErrorCode, message: string, status: ContentfulStatusCode) =>
  c.json({ error: { code, message } }, status)

/**
 * Answers anything a route or middleware throws with a bare 500: the message and the stack go to the
 * logs, never to the caller. `actor` is set only once `cfAccess` has passed.
 */
export function onError(err: Error, c: Context<AdminWorkerEnv>): Response {
  // An object, not a formatted string, so Workers Logs indexes the fields.
  console.error({
    message: 'unhandled error',
    method: c.req.method,
    path: c.req.path,
    actor: c.var.actor,
    error: err.message,
    stack: err.stack,
  })
  return refuse(c, ErrorCode.Internal, 'Internal error', 500)
}
