import { AdminHeader, UnknownAdminActor } from '@pocketvcr/shared'
import { createMiddleware } from 'hono/factory'
import type { AdminEnv } from '../env'
import { ErrorCode, errorBody } from '../errors'

/** The longest actor kept. Anything longer is cut: the header is a label, not a document. */
const MaxActorLength = 200

const sha256 = async (text: string): Promise<ArrayBuffer> =>
  crypto.subtle.digest('SHA-256', new TextEncoder().encode(text))

/**
 * Whether [presented] is [expected], compared in constant time. Both are hashed first, so the
 * comparison is always of two 32-byte digests and its time says nothing about either length. An
 * unset, empty or blank [expected] matches nothing, so a Worker deployed without the secret refuses
 * every request rather than admitting an empty header.
 */
export async function secretMatches(presented: string | undefined, expected: string | undefined): Promise<boolean> {
  if (expected === undefined || expected.trim() === '' || presented === undefined) return false
  const [a, b] = await Promise.all([sha256(presented), sha256(expected)])
  return crypto.subtle.timingSafeEqual(a, b)
}

/** Who made an admitted request: the trimmed `X-Admin-Actor`, or [UnknownAdminActor] when it names none. */
export function actorOf(header: string | undefined): string {
  const actor = header?.trim().slice(0, MaxActorLength) ?? ''
  return actor === '' ? UnknownAdminActor : actor
}

/**
 * The second lock of `/v1/admin/*` (docs/api.md, "Admin routes"). The first is where the routes are
 * served: only on the api's `AdminApi` entrypoint, which no route on the internet reaches and the
 * dashboard's Worker binds by name; `api.pocketvcr.com` answers them 404. That Worker checks the
 * operator's Cloudflare Access session, then stamps `X-Internal-Secret` and `X-Admin-Actor`. A
 * request is admitted only when the secret matches `INTERNAL_API_SECRET`; anything else is
 * `401 UNAUTHORIZED`.
 *
 * `X-Admin-Actor` goes into the context as `actor` and is written into the history and the audit
 * log. It never decides access.
 */
export const requireAdmin = createMiddleware<AdminEnv>(async (c, next) => {
  if (!(await secretMatches(c.req.header(AdminHeader.InternalSecret), c.env.INTERNAL_API_SECRET))) {
    return c.json(errorBody(ErrorCode.Unauthorized, 'Unauthorized'), 401)
  }
  c.set('actor', actorOf(c.req.header(AdminHeader.Actor)))
  return next()
})
