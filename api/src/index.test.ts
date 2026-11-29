// Tests through the Worker's own fetch handler, inside workerd, with the bindings of wrangler.jsonc
// served locally, so answers match `wrangler dev`.
import { EventLimits } from '@pocketvcr/shared'
import { env, exports } from 'cloudflare:workers'
import { describe, expect, test, vi } from 'vitest'
import worker from './index'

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

describe('the daily cron', () => {
  test('prunes the usage counts past their retention, keeps the rest, and logs how many went', async () => {
    const log = vi.spyOn(console, 'log').mockImplementation(() => {})
    const now = Date.now()
    const insert = env.ANALYTICS.prepare(
      `INSERT INTO event (id, name, install, session, ts, received_at, platform, version, build, os, model, language, form, standing, props)
       VALUES (?, 'copy_saved', '00000000-0000-4000-8000-000000000000', 's', ?, ?, 'ios', '1.0', '1', '18', 'iPhone17,2', 'en', 'phone', 'guest', '{}')`,
    )
    await env.ANALYTICS.batch([
      insert.bind('old', now - EventLimits.retentionMs - 60_000, now - EventLimits.retentionMs),
      insert.bind('kept', now, now),
    ])

    await worker.scheduled({ cron: '17 4 * * *', scheduledTime: now, noRetry() {} }, env)

    const { results } = await env.ANALYTICS.prepare('SELECT id FROM event').all<{ id: string }>()
    expect(results.map(({ id }) => id)).toEqual(['kept'])
    expect(log).toHaveBeenCalledWith({ message: 'usage counts pruned', pruned: 1 })
    log.mockRestore()
  })
})
