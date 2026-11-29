import type { Context } from 'hono'
import { z } from 'zod'
import { AppError, ErrorCode } from './errors'

/**
 * Reads `value` with `schema`, or throws a 400 `AppError` that names every problem with its path.
 */
export function parseOr400<T extends z.ZodType>(schema: T, value: unknown): z.output<T> {
  const result = schema.safeParse(value)
  if (!result.success) throw new AppError(ErrorCode.BadRequest, z.prettifyError(result.error), 400)
  return result.data
}

const notJson = () => new AppError(ErrorCode.BadRequest, 'The body is not JSON', 400)

/**
 * Parses `text` as JSON, or throws a 400 `AppError` when it is not JSON.
 */
export function parseJson(text: string): unknown {
  try {
    return JSON.parse(text) as unknown
  } catch {
    throw notJson()
  }
}

/**
 * Reads the request's JSON body with `schema`. A body that is not JSON, or that cannot be read
 * whole (the caller went away mid-body), also gets a 400.
 */
export async function jsonBody<T extends z.ZodType>(c: Context, schema: T): Promise<z.output<T>> {
  let text: string
  try {
    text = await c.req.text()
  } catch {
    throw notJson()
  }
  return parseOr400(schema, parseJson(text))
}

export function query<T extends z.ZodType>(c: Context, schema: T): z.output<T> {
  return parseOr400(schema, c.req.query())
}
