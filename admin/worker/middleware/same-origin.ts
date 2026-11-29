import { ErrorCode } from '@pocketvcr/shared'
import { createMiddleware } from 'hono/factory'
import type { AdminWorkerEnv } from '../env'
import { refuse } from '../errors'

const Safe = new Set(['GET', 'HEAD', 'OPTIONS'])

/**
 * Refuses a request that changes something unless it came from the dashboard's own page. The Access
 * session rides a cookie, which a browser sends with a form posted from any site, so a write needs
 * proof of its origin: an `Origin` equal to this one, and a `Sec-Fetch-Site`, when sent, of
 * `same-origin`. A write with neither header is refused too. Reads pass: they change nothing, and
 * another site cannot read the answer.
 */
export const sameOrigin = createMiddleware<AdminWorkerEnv>(async (c, next) => {
  if (Safe.has(c.req.method)) return next()
  const origin = c.req.header('Origin')
  const site = c.req.header('Sec-Fetch-Site')
  const own = new URL(c.req.url).origin
  const fromHere =
    (origin !== undefined || site !== undefined) &&
    (origin === undefined || origin === own) &&
    (site === undefined || site === 'same-origin')
  if (!fromHere) return refuse(c, ErrorCode.Forbidden, 'A change must come from the dashboard itself', 403)
  return next()
})
