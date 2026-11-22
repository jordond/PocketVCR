import type { Context } from 'hono'
import { z } from 'zod'
import { AppError, ErrorCode } from './errors'

/** [value] read by [schema], or a 400 `AppError` that names every problem with its path. */
export function parseOr400<T extends z.ZodType>(schema: T, value: unknown): z.output<T> {
  const result = schema.safeParse(value)
  if (!result.success) throw new AppError(ErrorCode.BadRequest, z.prettifyError(result.error), 400)
  return result.data
}

/** The request's JSON body read by [schema]. A body that is not JSON is a 400 too. */
export async function jsonBody<T extends z.ZodType>(c: Context, schema: T): Promise<z.output<T>> {
  let body: unknown
  try {
    body = await c.req.json()
  } catch {
    throw new AppError(ErrorCode.BadRequest, 'The body is not JSON', 400)
  }
  return parseOr400(schema, body)
}

/** The request's query string read by [schema]. */
export function query<T extends z.ZodType>(c: Context, schema: T): z.output<T> {
  return parseOr400(schema, c.req.query())
}
