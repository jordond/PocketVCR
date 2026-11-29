// The results' keys share KV `CONFIG` with the stored document. Checks that nothing that serves,
// edits or lists the document can read one as a document: GET /v1/config, the admin config
// routes, and `kit config`, which lists `CONFIG` with `--prefix remote_config` and then reads the
// key of that exact name.
import { AdminHeader, DefaultRemoteConfig, RemoteConfigKey, ResultsKvPrefix } from '@pocketvcr/shared'
import { env, exports } from 'cloudflare:workers'
import { beforeEach, describe, expect, test, vi } from 'vitest'
import { RcChart } from '../../lib/revenuecat-charts'
import { ConfigVersionHeader } from '../config/remote-config.routes'
import { RemoteConfigService } from '../config/remote-config.service'
import { ExperimentResultsCache, ResultsKey, variantsTag } from './experiment-results.cache'

/**
 * One of every key the results write, each holding a value a document reader could
 * mistake for a document.
 */
const keys = [
  ResultsKey.results('flyer', '0123456789ab', '2026-11-01', '2026-11-22'),
  ResultsKey.results('remote_config', '0123456789ab', '2026-11-01', '2026-11-22'),
  ResultsKey.failure('flyer', '0123456789ab', '2026-11-01', '2026-11-22'),
  ResultsKey.options(RcChart.Purchases),
  ResultsKey.refresh('flyer'),
]
const lookalike = JSON.stringify({ schema: 1, store: { featured: ['card'] } })

beforeEach(async () => {
  for (const key of keys) await env.CONFIG.put(key, lookalike, { metadata: { version: 99, publishedAt: 1 } })
})

describe('the results keys', () => {
  test('all start with the prefix, which is apart from the stored document', () => {
    for (const key of keys) {
      expect(key.startsWith(ResultsKvPrefix)).toBe(true)
      expect(key.startsWith(RemoteConfigKey)).toBe(false)
    }
  })

  test('are not served by GET /v1/config', async () => {
    const response = await exports.default.fetch(
      new Request('https://api.pocketvcr.com/v1/config', { headers: { 'cf-connecting-ip': '192.0.2.70' } }),
    )

    expect(await response.json()).toEqual(DefaultRemoteConfig)
    expect(response.headers.has(ConfigVersionHeader)).toBe(false)
    expect((await RemoteConfigService.from(env).read()).metadata).toBeNull()
  })

  test('are not read by the admin config routes', async () => {
    const response = await exports.AdminApi.fetch(
      new Request('https://api.internal/v1/admin/config', {
        headers: { 'cf-connecting-ip': '192.0.2.70', [AdminHeader.InternalSecret]: env.INTERNAL_API_SECRET },
      }),
    )

    expect(await response.json()).toMatchObject({ config: {}, version: null, served: null })
  })

  test('are not listed under the prefix kit config lists, nor named as its key', async () => {
    const listed = await env.CONFIG.list({ prefix: RemoteConfigKey })

    expect(listed.keys).toEqual([])
    expect(keys).not.toContain(RemoteConfigKey)
  })
})

describe('ExperimentResultsCache', () => {
  test('reads back only an ok answer in the shape, and a missing one as a miss', async () => {
    const cache = new ExperimentResultsCache(env.CONFIG)
    const body = {
      state: 'ok' as const,
      window: { from: '2026-11-01', to: '2026-11-22' },
      arms: [{ variant: 'control', purchases: 1, revenue: 2.99, customers: null }],
      other: null,
      incompleteFrom: null,
      fetchedAt: 5,
      retryAfterSeconds: null,
    }

    await cache.putResults('other_test', ['control'], body, 60)

    expect(await cache.results('other_test', ['control'], '2026-11-01', '2026-11-22')).toEqual({
      ...body,
      cached: true,
      refreshLimited: false,
      refreshFailed: null,
    })
    expect(await cache.results('other_test', ['control'], '2026-11-02', '2026-11-22')).toBeNull()
    expect(await cache.results('other_test', ['control', 'test'], '2026-11-01', '2026-11-22')).toBeNull()
    // The lookalike document under a results key is not an answer.
    const tag = await variantsTag(['control'])
    await env.CONFIG.put(ResultsKey.results('flyer', tag, '2026-11-01', '2026-11-22'), lookalike)
    expect(await cache.results('flyer', ['control'], '2026-11-01', '2026-11-22')).toBeNull()
  })

  test('keys an answer by the arms it was mapped to', async () => {
    expect(await variantsTag(['control', 'test'])).toBe(await variantsTag(['control', 'test']))
    expect(await variantsTag(['control', 'test'])).not.toBe(await variantsTag(['test', 'control']))
    expect(await variantsTag(['control', 'test'])).not.toBe(await variantsTag(['control', 'test2']))
  })

  test('tells a held refresh apart from a KV it cannot reach', async () => {
    vi.spyOn(console, 'warn').mockImplementation(() => undefined)
    const cache = new ExperimentResultsCache(env.CONFIG)
    expect(await cache.takeRefresh('a_test')).toBe('taken')
    expect(await cache.takeRefresh('a_test')).toBe('held')

    const broken = {
      get: () => Promise.reject(new Error('KV down')),
      put: () => Promise.reject(new Error('KV down')),
    } as unknown as KVNamespace
    expect(await new ExperimentResultsCache(broken).takeRefresh('a_test')).toBe('unknown')
    vi.restoreAllMocks()
  })
})
