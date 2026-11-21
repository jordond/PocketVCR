import type { Context } from 'hono'
import type { AppEnv } from './env'

/** Cache-Control for a response the app keeps and revalidates on every use: no shared cache keeps it. */
export const Revalidate = 'private, max-age=0, must-revalidate'

/** A strong entity tag of [value]'s JSON: the SHA-256 of it, quoted. Equal bodies, equal tags. */
export async function entityTagOf(value: unknown): Promise<string> {
  const digest = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(JSON.stringify(value)))
  const hex = [...new Uint8Array(digest)].map((byte) => byte.toString(16).padStart(2, '0')).join('')
  return `"${hex}"`
}

/**
 * Whether an `If-None-Match` [header] names [etag]. RFC 9110 §13.1.2: `*`, or a list of entity tags
 * compared weakly, so a `W/` prefix a proxy added still matches.
 */
export function matchesIfNoneMatch(header: string | undefined, etag: string): boolean {
  if (header === undefined || header.trim() === '') return false
  if (header.trim() === '*') return true
  const opaque = (tag: string) => tag.trim().replace(/^W\//, '')
  return header.split(',').some((candidate) => opaque(candidate) === opaque(etag))
}

/**
 * [body] as JSON with its content-hash `ETag` and [Revalidate], or a bodiless 304 with the same
 * headers when the request's `If-None-Match` already names it. Set any other header first.
 */
export async function revalidatedJson(c: Context<AppEnv>, body: unknown): Promise<Response> {
  const etag = await entityTagOf(body)
  c.header('ETag', etag)
  c.header('Cache-Control', Revalidate)
  if (matchesIfNoneMatch(c.req.header('If-None-Match'), etag)) return c.body(null, 304)
  return c.json(body)
}
