// Through the Worker's own fetch handler, inside workerd, with the bindings of wrangler.jsonc served
// locally: what `wrangler dev` would answer.
import { exports } from 'cloudflare:workers'
import { describe, expect, test } from 'vitest'

const get = (path: string, ip = '192.0.2.1'): Promise<Response> =>
  exports.default.fetch(new Request(`https://api.pocketvcr.com${path}`, { headers: { 'cf-connecting-ip': ip } }))

describe('GET /health', () => {
  test('answers ok as JSON', async () => {
    const response = await get('/health')

    expect(response.status).toBe(200)
    expect(response.headers.get('content-type')).toMatch(/^application\/json/)
    expect(await response.json()).toEqual({ ok: true })
  })
})

describe('a path no route matches', () => {
  test('answers 404 in the error shape', async () => {
    const response = await get('/nothing-here')

    expect(response.status).toBe(404)
    expect(await response.json()).toEqual({ error: { code: 'NOT_FOUND', message: 'Not found' } })
  })
})

describe('the per-IP rate limit', () => {
  // The 429 itself is tested against a fake binding in middleware/rate-limit.test.ts: Miniflare's
  // windows align to wall-clock minutes, so spending 120 requests here fails whenever the loop
  // crosses a minute. This only checks that the real binding is wired and lets a request through.
  test('lets a first request from an IP through', async () => {
    expect((await get('/health', '203.0.113.9')).status).toBe(200)
  })
})
