import { createMiddleware } from 'hono/factory'
import type { AppEnv } from '../env'
import { ErrorCode, errorBody } from '../errors'

/** The window of `LIMIT_IP` and `LIMIT_EVENTS` in wrangler.jsonc, sent back as Retry-After. Keep them equal. */
export const LIMIT_IP_PERIOD_SECONDS = 60

/** The rate limit bindings: `LIMIT_IP` for every route but `/v1/events`, which has `LIMIT_EVENTS`. */
type LimitBinding = 'LIMIT_IP' | 'LIMIT_EVENTS'

/**
 * The bucket a caller's IP is charged to. An IPv4 address is its own bucket. An IPv6 address is
 * keyed on its /64: one subscriber is usually handed a whole /64, so keying on the full address
 * would give a single caller 2^64 buckets. A missing header (only a local request) is `unknown`.
 */
export function ipBucketKey(ip: string | undefined): string {
  if (!ip) return 'ip:unknown'
  if (!ip.includes(':')) return `ip:${ip}`
  // An IPv4 address written as IPv6 is still that IPv4 caller.
  const mapped = /^::ffff:(\d{1,3}(?:\.\d{1,3}){3})$/i.exec(ip)?.[1]
  if (mapped) return `ip:${mapped}`
  return `ip6:${ipv6Prefix64(ip)}`
}

/**
 * The first four groups of an IPv6 address, each without leading zeros, so every spelling of one
 * /64 gives one key. `::` is expanded first. An address that does not parse keys on itself.
 */
function ipv6Prefix64(ip: string): string {
  const address = ip.toLowerCase().split('%')[0] ?? ''
  const halves = address.split('::')
  if (halves.length > 2) return address
  const head = halves[0] ? halves[0].split(':') : []
  const tail = halves[1] ? halves[1].split(':') : []
  // An embedded IPv4 tail (`::ffff:192.0.2.1`) fills two groups.
  const tailGroups = tail.length + (tail.at(-1)?.includes('.') ? 1 : 0)
  const missing = halves.length === 2 ? 8 - head.length - tailGroups : 0
  const groups = [...head, ...Array<string>(Math.max(missing, 0)).fill('0'), ...tail]
  const prefix = groups.slice(0, 4)
  if (prefix.length < 4 || prefix.some((group) => !/^[0-9a-f]{1,4}$/.test(group))) return address
  return `${prefix.map((group) => group.replace(/^0+(?=.)/, '')).join(':')}::/64`
}

/**
 * Charges one request to the caller's bucket in the [binding] and answers 429 when that
 * empties it. Cloudflare sets `cf-connecting-ip` on every request that reaches the Worker.
 *
 * The binding reports only whether the request is allowed, not when the bucket refills, so
 * Retry-After is the whole window.
 *
 * It fails open: when the binding is missing or `limit()` rejects, the request goes through and
 * the failure is logged. A broken limiter would otherwise answer every route with a 500, the
 * health check among them.
 */
const limitWith = (binding: LimitBinding) =>
  createMiddleware<AppEnv>(async (c, next) => {
    const key = ipBucketKey(c.req.header('cf-connecting-ip'))
    let success: boolean
    try {
      success = (await c.env[binding].limit({ key })).success
    } catch (err) {
      // An object, not a formatted string, so Workers Logs indexes the fields.
      console.error({
        message: 'rate limit unavailable, request let through',
        path: c.req.path,
        error: err instanceof Error ? err.message : String(err),
      })
      return next()
    }
    if (success) return next()
    c.header('Retry-After', String(LIMIT_IP_PERIOD_SECONDS))
    return c.json(errorBody(ErrorCode.RateLimited, 'Too many requests'), 429)
  })

export const limitByIp = limitWith('LIMIT_IP')

/** The same, charged to `LIMIT_EVENTS`: the usage counts have an allowance of their own. */
export const limitEvents = limitWith('LIMIT_EVENTS')
