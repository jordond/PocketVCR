import { AdminHeader, ErrorCode } from '@pocketvcr/shared'
import { type Context, Hono } from 'hono'
import type { AdminWorkerEnv } from '../env'
import { refuse } from '../errors'

/**
 * Prefix of the dashboard's calls. It maps to one tree of the api, and nothing else on
 * the api is reachable.
 */
const Prefix = '/api'
const Upstream = '/v1/admin'

/**
 * Host that never resolves. The request goes to the api Worker through the `API` service binding,
 * which ignores the host.
 */
const InternalOrigin = 'https://api.internal'

/**
 * Headers the browser sent that must not reach the api: its credentials and any claim to the trust
 * this Worker adds. `Cookie` carries the Access session (and Cloudflare's own cookies).
 * `Authorization` carries whatever the browser adds. The `Cf-Access-*` headers carry the Access
 * token, which `cfAccess` has already verified. `X-Internal-Secret` and `X-Admin-Actor` are removed
 * and then set by this Worker, so a browser can neither guess the secret through here nor name
 * another actor. Names are matched case-insensitively, as `Headers` does.
 */
const Stripped = ['cookie', 'authorization', AdminHeader.InternalSecret.toLowerCase(), AdminHeader.Actor.toLowerCase()]
const StrippedPrefix = 'cf-access-'

/**
 * Returns the headers to forward: the caller's, without `Stripped` and without any
 * `Cf-Access-*` header.
 */
export function forwardedHeaders(incoming: Headers): Headers {
  const headers = new Headers()
  incoming.forEach((value, name) => {
    const lower = name.toLowerCase()
    if (Stripped.includes(lower) || lower.startsWith(StrippedPrefix)) return
    headers.append(name, value)
  })
  return headers
}

/**
 * Returns the api URL for a dashboard `requestUrl` under `/api/`, or null when its path could leave
 * `/v1/admin/`. The URL parser has already resolved `.` and `..` segments, including their `%2e`
 * spellings. What remains to refuse is a segment the api could read differently: an encoded slash
 * or backslash, a backslash, an encoded dot, or an empty segment. The query string is kept.
 */
export function upstreamUrl(requestUrl: string): URL | null {
  const url = new URL(requestUrl)
  if (!url.pathname.startsWith(`${Prefix}/`)) return null
  const rest = url.pathname.slice(Prefix.length)
  if (/%2e|%2f|%5c|\\|\/\//i.test(rest) || /\/\.\.?(\/|$)/.test(rest)) return null
  const upstream = new URL(`${Upstream}${rest}${url.search}`, InternalOrigin)
  if (upstream.origin !== InternalOrigin || !upstream.pathname.startsWith(`${Upstream}/`)) return null
  return upstream
}

/**
 * Forwards `/api/*` to the api's `/v1/admin/*`, over the service binding. `cfAccess` has verified
 * the operator. This strips what the browser sent (`forwardedHeaders`) and sets `X-Internal-Secret`
 * and `X-Admin-Actor`, the only trust the api reads. `cf-connecting-ip` is forwarded, so the api's
 * per-IP rate limit counts the operator's address. The answer comes back as the api gave it.
 */
async function forward(c: Context<AdminWorkerEnv>): Promise<Response> {
  const url = upstreamUrl(c.req.url)
  if (url === null) return refuse(c, ErrorCode.NotFound, 'Not found', 404)
  const headers = forwardedHeaders(c.req.raw.headers)
  headers.set(AdminHeader.InternalSecret, c.env.INTERNAL_API_SECRET ?? '')
  headers.set(AdminHeader.Actor, c.var.actor)
  const method = c.req.method
  const hasBody = method !== 'GET' && method !== 'HEAD'
  const response = await c.env.API.fetch(
    new Request(url, { method, headers, redirect: 'manual', ...(hasBody ? { body: c.req.raw.body } : {}) }),
  )
  return new Response(response.body, response)
}

export const proxyRoutes = new Hono<AdminWorkerEnv>()
  // Answers who is signed in here, since the api knows nothing about the session.
  .get(`${Prefix}/me`, (c) => c.json({ actor: c.var.actor }))
  .all(`${Prefix}/*`, forward)
