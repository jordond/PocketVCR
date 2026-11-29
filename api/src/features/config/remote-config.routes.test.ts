// Tests GET /v1/config through the Worker's own fetch handler, against the local KV and D1.
import { DefaultRemoteConfig, RemoteConfigKey, RequestHeader } from '@pocketvcr/shared'
import { env, exports } from 'cloudflare:workers'
import { describe, expect, test } from 'vitest'
import { Revalidate } from '../../http-cache'
import { ConfigVersionHeader } from './remote-config.routes'
import { RemoteConfigService } from './remote-config.service'

const get = (headers: Record<string, string> = {}): Promise<Response> =>
  exports.default.fetch(
    new Request('https://api.pocketvcr.com/v1/config', { headers: { 'cf-connecting-ip': '192.0.2.10', ...headers } }),
  )

const publish = (partial: unknown) => RemoteConfigService.from(env).publish(partial, { actor: 'test' })

const flyerOff = { store: { placements: { shelf_flyer: { enabled: false } } } }

describe('GET /v1/config', () => {
  test('serves the default when KV holds nothing', async () => {
    const response = await get()

    expect(response.status).toBe(200)
    expect(response.headers.get('content-type')).toMatch(/^application\/json/)
    expect(await response.json()).toEqual(DefaultRemoteConfig)
    expect(response.headers.has('Last-Modified')).toBe(false)
    expect(response.headers.has(ConfigVersionHeader)).toBe(false)
  })

  test('serves the stored document, with when it was published and its version', async () => {
    const { version, publishedAt } = await publish(flyerOff)

    const response = await get()

    expect(await response.json()).toEqual({
      ...DefaultRemoteConfig,
      store: { ...DefaultRemoteConfig.store, placements: { shelf_flyer: { enabled: false } } },
    })
    expect(response.headers.get('Last-Modified')).toBe(new Date(publishedAt).toUTCString())
    expect(response.headers.get(ConfigVersionHeader)).toBe(String(version))
  })

  test('answers with a revalidate policy and varies on every fact header', async () => {
    const response = await get()

    expect(response.headers.get('Cache-Control')).toBe(Revalidate)
    const vary = (response.headers.get('Vary') ?? '').split(',').map((name) => name.trim())
    expect(vary).toEqual(expect.arrayContaining(Object.values(RequestHeader)))
  })

  test('gives the same ETag to every request for one document, and a new one after a publish', async () => {
    const first = (await get()).headers.get('ETag')
    const second = (await get({ [RequestHeader.Platform]: 'ios' })).headers.get('ETag')
    await publish(flyerOff)
    const third = (await get()).headers.get('ETag')

    expect(first).toMatch(/^"[0-9a-f]{64}"$/)
    expect(second).toBe(first)
    expect(third).not.toBe(first)
  })

  test('answers 304 with no body when If-None-Match names the ETag, and 200 when it does not', async () => {
    await publish(flyerOff)
    const etag = (await get()).headers.get('ETag') ?? ''

    const unchanged = await get({ 'If-None-Match': etag })
    const weak = await get({ 'If-None-Match': `"other", W/${etag}` })
    const changed = await get({ 'If-None-Match': '"other"' })

    expect(unchanged.status).toBe(304)
    expect(await unchanged.text()).toBe('')
    expect(unchanged.headers.get('ETag')).toBe(etag)
    expect(unchanged.headers.get('Cache-Control')).toBe(Revalidate)
    expect(weak.status).toBe(304)
    expect(changed.status).toBe(200)
  })

  test('serves the default, with no version or publish time, when the stored value is not JSON or not a document', async () => {
    for (const value of ['{not json', '[1, 2]', '"text"']) {
      await env.CONFIG.put(RemoteConfigKey, value, { metadata: { version: 4, publishedAt: 99 } })

      const response = await get()

      expect(response.status).toBe(200)
      expect(await response.json()).toEqual(DefaultRemoteConfig)
      expect(response.headers.has('Last-Modified')).toBe(false)
      expect(response.headers.has(ConfigVersionHeader)).toBe(false)
    }
  })

  test('never serves a server-only key the stored document carries', async () => {
    await publish({
      ...flyerOff,
      conditions: [{ id: 'guests', label: 'Guests', criteria: { member: false } }],
      overrides: { 'store.placements.shelf_flyer.enabled': { guests: true } },
      experiments: [{ key: 'flyer_after_tap', arms: [{ variant: 'keep', percent: { min: 0, max: 100 } }] }],
    })
    await publish({
      store: { promos: [{ id: 'p', target: 'card', placements: ['shelf_flyer'], conditionIds: ['guests'] }] },
    })

    const body = (await (
      await get({ [RequestHeader.Install]: 'install-1', [RequestHeader.Member]: 'false' })
    ).json()) as Record<string, unknown>

    expect(Object.keys(body).sort()).toEqual(['experiments', 'schema', 'store'])
    expect(body.experiments).toEqual([{ key: 'flyer_after_tap', variant: 'keep' }])
    for (const key of ['conditions', 'overrides', 'conditionIds', 'arms', 'percent', 'criteria', 'guests']) {
      expect(JSON.stringify(body)).not.toContain(key)
    }
  })

  test('serves a rolled-back document again', async () => {
    const before = await publish({ store: { featured: ['card'] } })
    const etagBefore = (await get()).headers.get('ETag')
    await publish({ store: { featured: ['store'] } })

    await RemoteConfigService.from(env).rollback(before.version, { actor: 'test' })
    const response = await get()

    expect(response.headers.get('ETag')).toBe(etagBefore)
    expect(((await response.json()) as typeof DefaultRemoteConfig).store.featured).toEqual(['card'])
  })
})
