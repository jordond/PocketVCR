import type { Context } from 'hono'
import { HTTPException } from 'hono/http-exception'
import type { AppEnv } from '../env'
import { AppError, ErrorCode, errorBody } from '../errors'

/**
 * Answers every error a route or middleware throws. An `AppError` keeps its status, code and
 * message. A Hono `HTTPException` (a body that will not parse, say) keeps its status, and a 4xx one
 * its message, under the code for that status. Anything else is logged, stack and all, and
 * answered with a bare 500: the stack and the message stay in the logs and never reach the caller.
 */
export function onError(err: Error, c: Context<AppEnv>): Response {
  if (err instanceof AppError) {
    return c.json(errorBody(err.code, err.message, err.problems), err.status)
  }
  // Hono's own answer to one is a plain-text body. The house shape replaces it. A 5xx falls through
  // to the bare 500 below, with its status, so its message stays in the logs.
  if (err instanceof HTTPException && err.status < 500) {
    return c.json(errorBody(codeFor(err.status), err.message || 'Request failed'), err.status)
  }
  // An object, not a formatted string, so Workers Logs indexes the fields.
  console.error({
    message: 'unhandled error',
    method: c.req.method,
    path: c.req.path,
    error: err.message,
    stack: err.stack,
  })
  const status = err instanceof HTTPException ? err.status : 500
  return c.json(errorBody(ErrorCode.Internal, 'Internal error'), status)
}

/**
 * The answer to a path no route matches, in the same shape as every other error.
 */
export function notFound(c: Context<AppEnv>): Response {
  return c.json(errorBody(ErrorCode.NotFound, 'Not found'), 404)
}

/**
 * The code of a 4xx `HTTPException`'s status: its own where `ErrorCode` has one, `BAD_REQUEST`
 * otherwise.
 */
const CodeOfStatus: Partial<Record<number, ErrorCode>> = {
  401: ErrorCode.Unauthorized,
  403: ErrorCode.Forbidden,
  404: ErrorCode.NotFound,
  409: ErrorCode.Conflict,
  410: ErrorCode.Gone,
  413: ErrorCode.PayloadTooLarge,
  429: ErrorCode.RateLimited,
}

const codeFor = (status: number): ErrorCode => CodeOfStatus[status] ?? ErrorCode.BadRequest
