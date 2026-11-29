import { ErrorCode } from '@pocketvcr/shared'
import type { MiddlewareHandler } from 'hono'
import { createMiddleware } from 'hono/factory'
import { createRemoteJWKSet, type JWTVerifyGetKey, jwtVerify } from 'jose'
import type { AdminWorkerEnv, Bindings } from '../env'
import { refuse } from '../errors'

/**
 * The header Cloudflare Access puts the signed-in user's token in.
 */
export const AccessTokenHeader = 'Cf-Access-Jwt-Assertion'

export const DevActor = 'dev@pocketvcr.local'

/**
 * The keys that sign a team's Access tokens, by team domain.
 */
export type KeysFor = (teamDomain: string) => JWTVerifyGetKey

const remoteKeySets = new Map<string, JWTVerifyGetKey>()

/**
 * The team's published keys, fetched and cached by jose, one key set per team for the isolate's life.
 */
export const remoteKeys: KeysFor = (teamDomain) => {
  let keys = remoteKeySets.get(teamDomain)
  if (keys === undefined) {
    keys = createRemoteJWKSet(new URL(`https://${teamDomain}/cdn-cgi/access/certs`))
    remoteKeySets.set(teamDomain, keys)
  }
  return keys
}

/**
 * Whether the dashboard's authentication is off, for local development. It takes two values, because
 * this answering true opens an admin panel that stamps the internal secret on every call it proxies.
 * `ENVIRONMENT` alone is one committed string away from that. The blank audience is what a deploy
 * cannot reach: wrangler.jsonc holds a non-blank one (a placeholder that verifies nothing, then the
 * real tag), and the blank override lives only in `.dev.vars`, which `kit env sync` writes on each
 * machine, git ignores, and nothing pushes.
 */
export const devBypassOpen = (env: Pick<Bindings, 'ENVIRONMENT' | 'CF_ACCESS_AUD'>): boolean =>
  env.ENVIRONMENT === 'dev' && env.CF_ACCESS_AUD === ''

/**
 * The gate of `/api/*` (docs/admin.md). Verifies the Cloudflare Access token in
 * `Cf-Access-Jwt-Assertion` with jose against the team's keys: RS256 only, the audience
 * `CF_ACCESS_AUD`, the issuer `https://<CF_ACCESS_TEAM_DOMAIN>`, and not expired. The token's email
 * becomes the request's `actor`.
 *
 * No token is `401`. A token that does not verify, or names no email, is `403`. A Worker with no
 * audience or team configured refuses every request, unless the dev bypass is open.
 */
export function cfAccess(keysFor: KeysFor = remoteKeys): MiddlewareHandler<AdminWorkerEnv> {
  return createMiddleware<AdminWorkerEnv>(async (c, next) => {
    if (devBypassOpen(c.env)) {
      c.set('actor', DevActor)
      return next()
    }
    const token = c.req.header(AccessTokenHeader)
    if (token === undefined || token.trim() === '') {
      return refuse(c, ErrorCode.Unauthorized, 'No Cloudflare Access session', 401)
    }
    // Both read as blank when absent: a var dropped from wrangler.jsonc, a secret never set.
    const audience = ((c.env.CF_ACCESS_AUD as string | undefined) ?? '').trim()
    const team = (c.env.CF_ACCESS_TEAM_DOMAIN ?? '').trim()
    if (audience === '' || team === '') {
      console.error({ message: 'cloudflare access is not configured', path: c.req.path })
      return refuse(c, ErrorCode.Forbidden, 'Cloudflare Access is not configured', 403)
    }
    let email: unknown
    try {
      const { payload } = await jwtVerify(token, keysFor(team), {
        audience,
        issuer: `https://${team}`,
        algorithms: ['RS256'],
      })
      email = payload.email
    } catch (err) {
      console.warn({
        message: 'cloudflare access token refused',
        error: err instanceof Error ? err.message : String(err),
      })
      return refuse(c, ErrorCode.Forbidden, 'The Cloudflare Access session does not verify', 403)
    }
    if (typeof email !== 'string' || email.trim() === '') {
      return refuse(c, ErrorCode.Forbidden, 'The Cloudflare Access session names no email', 403)
    }
    c.set('actor', email.trim())
    return next()
  })
}
