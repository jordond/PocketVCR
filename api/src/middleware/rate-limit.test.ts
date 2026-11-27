import { env } from 'cloudflare:workers'
import { afterEach, describe, expect, test, vi } from 'vitest'
import { app } from '../index'
import { ipBucketKey } from './rate-limit'

// A fake LIMIT_IP: records every bucket key it is asked about and answers a fixed verdict, so a
// test can assert the key and force a 429 without spending a real window. Miniflare's windows
// align to wall-clock minutes, so spending one for real fails whenever the loop crosses a minute.
class FakeRateLimit implements RateLimit {
  readonly keys: string[] = []
  constructor(private readonly verdict: boolean) {}

  limit = async ({ key }: { key: string }): Promise<{ success: boolean }> => {
    this.keys.push(key)
    return { success: this.verdict }
  }
}

const SECRET = 'connection string postgres://user:hunter2@db'

const health = (bindings: Cloudflare.Env, ip?: string): Promise<Response> =>
  Promise.resolve(app.request('/health', ip ? { headers: { 'cf-connecting-ip': ip } } : {}, bindings))

afterEach(() => {
  vi.restoreAllMocks()
})

describe('limitByIp', () => {
  test('lets a request through while its bucket has room', async () => {
    const limiter = new FakeRateLimit(true)

    const response = await health({ ...env, LIMIT_IP: limiter }, '192.0.2.1')

    expect(response.status).toBe(200)
    expect(limiter.keys).toEqual(['ip:192.0.2.1'])
  })

  test('answers 429 with Retry-After in the error shape once the bucket is empty', async () => {
    const response = await health({ ...env, LIMIT_IP: new FakeRateLimit(false) }, '198.51.100.7')

    expect(response.status).toBe(429)
    expect(response.headers.get('retry-after')).toBe('60')
    expect(await response.json()).toEqual({ error: { code: 'RATE_LIMITED', message: 'Too many requests' } })
  })

  test('charges an IPv6 caller to its /64', async () => {
    const limiter = new FakeRateLimit(true)

    await health({ ...env, LIMIT_IP: limiter }, '2001:db8:aa:bb:1:2:3:4')
    await health({ ...env, LIMIT_IP: limiter }, '2001:db8:aa:bb:ffff::9')

    expect(limiter.keys).toEqual(['ip6:2001:db8:aa:bb::/64', 'ip6:2001:db8:aa:bb::/64'])
  })

  test('fails open when limit() rejects, and logs it without the caller seeing it', async () => {
    const log = vi.spyOn(console, 'error').mockImplementation(() => {})
    const broken: Cloudflare.Env = { ...env, LIMIT_IP: { limit: () => Promise.reject(new Error(SECRET)) } }

    const response = await health(broken, '192.0.2.1')

    expect(response.status).toBe(200)
    expect(await response.json()).toEqual({ ok: true })
    expect(log).toHaveBeenCalledWith(expect.objectContaining({ path: '/health', error: SECRET }))
  })

  test('fails open when the binding is missing', async () => {
    const log = vi.spyOn(console, 'error').mockImplementation(() => {})
    const { LIMIT_IP: _, ...withoutLimiter } = env

    const response = await health(withoutLimiter as Cloudflare.Env, '192.0.2.1')

    expect(response.status).toBe(200)
    expect(log).toHaveBeenCalledOnce()
  })
})

describe('ipBucketKey', () => {
  test('keys an IPv4 address on the whole address', () => {
    expect(ipBucketKey('203.0.113.9')).toBe('ip:203.0.113.9')
  })

  test('keys a request with no address on one shared bucket', () => {
    expect(ipBucketKey(undefined)).toBe('ip:unknown')
    expect(ipBucketKey('')).toBe('ip:unknown')
  })

  test('keys an IPv6 address on its /64', () => {
    expect(ipBucketKey('2001:db8:1:2:3:4:5:6')).toBe('ip6:2001:db8:1:2::/64')
  })

  test('gives every spelling of one /64 the same key', () => {
    const key = 'ip6:2001:db8:0:1::/64'
    expect(ipBucketKey('2001:0db8:0000:0001:aaaa:bbbb:cccc:dddd')).toBe(key)
    expect(ipBucketKey('2001:DB8:0:1::1')).toBe(key)
    expect(ipBucketKey('2001:db8:0:1::')).toBe(key)
    expect(ipBucketKey('2001:db8:0:1::1%eth0')).toBe(key)
  })

  test('expands a :: that falls inside the prefix', () => {
    expect(ipBucketKey('2001:db8::1')).toBe('ip6:2001:db8:0:0::/64')
    expect(ipBucketKey('::1')).toBe('ip6:0:0:0:0::/64')
  })

  test('keys an IPv4-mapped IPv6 address on its IPv4 address', () => {
    expect(ipBucketKey('::ffff:192.0.2.1')).toBe('ip:192.0.2.1')
  })

  test('keeps two /64s apart', () => {
    expect(ipBucketKey('2001:db8:0:1::1')).not.toBe(ipBucketKey('2001:db8:0:2::1'))
  })

  test('keys an address that does not parse on itself', () => {
    expect(ipBucketKey('2001:db8::1::2')).toBe('ip6:2001:db8::1::2')
    expect(ipBucketKey('zz:1')).toBe('ip6:zz:1')
  })
})
