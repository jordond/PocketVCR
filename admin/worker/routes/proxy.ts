import { AdminHeader } from '@pocketvcr/shared'
import type { Context } from 'hono'
import { Hono } from 'hono'
import type { AdminWorkerEnv } from '../env'
import { ErrorCode, refuse } from '../errors'

/** The dashboard's prefix, and the api's tree it maps to. Nothing else on the api is reachable. */
const Prefix = '/api'
const Upstream = '/v1/admin'

/**
 * A host that never resolves: the request is handed to the api Worker through the `API` service
 * binding, which ignores it.
 */
const InternalOrigin = 'https://api.internal'

/**
 * What the browser sent that must not reach the api: its credentials and any claim to the trust this
 * Worker stamps. `Cookie` carries the Access session (and Cloudflare's own cookies), `Authorization`
 * whatever the browser adds, the `Cf-Access-*` headers the Access token, which `cfAccess` has already
 * spent. `X-Internal-Secret` and `X-Admin-Actor` are removed and then stamped by this Worker, so a
 * browser can neither guess the secret through here nor name another actor. Names are matched
 * without regard to case, as `Headers` does.
 */
const Stripped = ['cookie', 'authorization', AdminHeader.InternalSecret.toLowerCase(), AdminHeader.Actor.toLowerCase()]
const StrippedPrefix = 'cf-access-'

/** The headers to send on: the caller's, without [Stripped] and every `Cf-Access-*` one. */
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
 * The api URL for a dashboard [requestUrl] under `/api/`, or null when its path could leave
 * `/v1/admin/`. The URL parser has already resolved `.` and `..` segments, `%2e` spellings of them
 * among them; what is left to refuse is a segment the api could read differently: an encoded slash
 * or backslash, a backslash, an encoded dot, or an empty segment. The query string goes along.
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
 * `/api/*` → the api's `/v1/admin/*`, over the service binding. `cfAccess` has verified the operator;
 * this strips what the browser sent ([forwardedHeaders]) and stamps `X-Internal-Secret` and
 * `X-Admin-Actor`, the only trust the api reads. `cf-connecting-ip` goes along, so the api's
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
  // Who is signed in, answered here: the api has no notion of the session.
  .get(`${Prefix}/me`, (c) => c.json({ actor: c.var.actor }))
  .all(`${Prefix}/*`, forward)
