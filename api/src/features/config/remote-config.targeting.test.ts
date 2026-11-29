// GET /v1/config resolving conditions and experiments for each request, through the Worker's own
// fetch handler against the local KV and D1, and the stored fixtures of contract/stored-config/
// published and asked for (docs/api.md, "Serving" and "The contract"). vite.config.ts hands the
// fixtures in as TEST_STORED_FIXTURES.
import {
  AdminHeader,
  bucketOf,
  type ConfigFacts,
  DefaultRemoteConfig,
  experimentSeed,
  RemoteConfigKey,
  RequestHeader,
} from '@pocketvcr/shared'
import { env, exports } from 'cloudflare:workers'
import { describe, expect, test, vi } from 'vitest'
import { testEnv } from '../../test/env'
import { RemoteConfigService } from './remote-config.service'

const { TEST_STORED_FIXTURES } = testEnv

const get = (headers: Record<string, string> = {}): Promise<Response> =>
  exports.default.fetch(
    new Request('https://api.pocketvcr.com/v1/config', { headers: { 'cf-connecting-ip': '192.0.2.12', ...headers } }),
  )

function headersOf(facts: ConfigFacts): Record<string, string> {
  const headers: Record<string, string> = {}
  if (facts.install !== undefined) headers[RequestHeader.Install] = facts.install
  if (facts.platform !== undefined) headers[RequestHeader.Platform] = facts.platform
  if (facts.version !== undefined) headers[RequestHeader.Version] = facts.version
  if (facts.build !== undefined) headers[RequestHeader.Build] = facts.build
  if (facts.locale !== undefined) headers[RequestHeader.Locale] = facts.locale
  if (facts.member !== undefined) headers[RequestHeader.Member] = String(facts.member)
  return headers
}

/**
 * An install id whose bucket for `seed` is in [min, max), found by counting.
 */
function installIn(seed: string, min: number, max: number): string {
  for (let at = 0; ; at++) {
    const bucket = bucketOf(seed, `install-${at}`)
    if (bucket >= min && bucket < max) return `install-${at}`
  }
}

const halves = {
  experiments: [
    {
      key: 'flyer_after_tap',
      arms: [
        { variant: 'put_away', percent: { min: 0, max: 50 } },
        { variant: 'keep', percent: { min: 50, max: 100 }, promos: { launch: { keepAfterTap: true } } },
      ],
    },
  ],
  store: { promos: [{ id: 'launch', target: 'card', placements: ['shelf_flyer'] }] },
}

const keeper = installIn(experimentSeed('flyer_after_tap'), 50, 100)
const putter = installIn(experimentSeed('flyer_after_tap'), 0, 50)

const assignments = async (response: Response) => ((await response.json()) as typeof DefaultRemoteConfig).experiments

describe('GET /v1/config with an experiment', () => {
  test('serves two installs in different buckets different arms, each with an ETag of its own', async () => {
    await RemoteConfigService.from(env).publish(halves, { actor: 'test' })

    const kept = await get({ [RequestHeader.Install]: keeper })
    const put = await get({ [RequestHeader.Install]: putter })

    expect(await assignments(kept)).toEqual([{ key: 'flyer_after_tap', variant: 'keep' }])
    expect(await assignments(put)).toEqual([{ key: 'flyer_after_tap', variant: 'put_away' }])
    expect(kept.headers.get('ETag')).not.toBe(put.headers.get('ETag'))
  })

  test('serves one install the same arm and the same ETag every time, and 304 when it sends it back', async () => {
    await RemoteConfigService.from(env).publish(halves, { actor: 'test' })

    const first = await get({ [RequestHeader.Install]: keeper })
    const etag = first.headers.get('ETag') ?? ''
    const second = await get({ [RequestHeader.Install]: keeper })
    const unchanged = await get({ [RequestHeader.Install]: keeper, 'If-None-Match': etag })
    const otherArm = await get({ [RequestHeader.Install]: putter, 'If-None-Match': etag })

    expect(await assignments(second)).toEqual(await assignments(first))
    expect(second.headers.get('ETag')).toBe(etag)
    expect(unchanged.status).toBe(304)
    expect(otherArm.status).toBe(200)
  })

  test('puts a request with no install id in no experiment', async () => {
    await RemoteConfigService.from(env).publish(halves, { actor: 'test' })

    expect(await assignments(await get())).toEqual([])
  })

  test('serves a time condition by the time of the request', async () => {
    await RemoteConfigService.from(env).publish(
      {
        conditions: [
          { id: 'december', label: 'December', criteria: { from: '2026-12-01T00:00:00Z', to: '2027-01-01T00:00:00Z' } },
        ],
        overrides: { 'store.placements.shelf_flyer.enabled': { december: false } },
      },
      { actor: 'test' },
    )
    const flyer = async () => ((await (await get()).json()) as typeof DefaultRemoteConfig).store.placements.shelf_flyer

    vi.useFakeTimers({ toFake: ['Date'] })
    try {
      vi.setSystemTime(new Date('2026-11-30T23:59:59Z'))
      expect(await flyer()).toBeUndefined()
      vi.setSystemTime(new Date('2026-12-01T00:00:00Z'))
      expect(await flyer()).toEqual({ enabled: false })
    } finally {
      vi.useRealTimers()
    }
  })

  test('serves the default when the stored document cannot be read', async () => {
    await env.CONFIG.put(RemoteConfigKey, '{not json')

    expect(await (await get({ [RequestHeader.Install]: keeper })).json()).toEqual(DefaultRemoteConfig)
  })

  test('still serves a row published in the served shape before targeting', async () => {
    const row = {
      schema: 1,
      store: { placements: { shelf_flyer: { enabled: false } }, promos: [], featured: ['card'] },
      experiments: [],
    }
    await env.CONFIG.put(RemoteConfigKey, JSON.stringify(row), { metadata: { version: 1, publishedAt: 1 } })

    expect(await (await get({ [RequestHeader.Install]: keeper, [RequestHeader.Member]: 'true' })).json()).toEqual(row)
  })
})

describe('PUT /v1/admin/config with conditions and experiments', () => {
  const put = (body: unknown) =>
    exports.AdminApi.fetch(
      new Request('https://api.internal/v1/admin/config', {
        method: 'PUT',
        headers: {
          'cf-connecting-ip': '192.0.2.51',
          'content-type': 'application/json',
          [AdminHeader.InternalSecret]: env.INTERNAL_API_SECRET,
          [AdminHeader.Actor]: 'ops@pocketvcr.com',
        },
        body: JSON.stringify(body),
      }),
    )

  test('publishes them, stores them as written and serves their result', async () => {
    const config = {
      ...halves,
      conditions: [{ id: 'guests', label: 'Guests', criteria: { member: false } }],
      overrides: { 'store.placements.shelf_flyer.enabled': { guests: false } },
    }

    const response = await put({ config })
    const body = (await response.json()) as { config: Record<string, unknown>; warnings: unknown[] }

    expect(response.status).toBe(200)
    expect(body.config.conditions).toEqual(config.conditions)
    expect(body.config.overrides).toEqual(config.overrides)
    expect(body.config.experiments).toEqual(config.experiments)
    expect(body.warnings).toEqual([])
    const served = (await (
      await get({ [RequestHeader.Install]: keeper, [RequestHeader.Member]: 'false' })
    ).json()) as typeof DefaultRemoteConfig
    expect(served.store.placements.shelf_flyer).toEqual({ enabled: false })
    expect(served.experiments).toEqual([{ key: 'flyer_after_tap', variant: 'keep' }])
  })

  test('removes an override sent as null, as the dashboard sends one', async () => {
    await put({
      config: {
        conditions: [{ id: 'guests', label: 'Guests', criteria: { member: false } }],
        overrides: { 'store.placements.shelf_flyer.enabled': { guests: false } },
      },
    })

    const response = await put({ config: { overrides: { 'store.placements.shelf_flyer.enabled': { guests: null } } } })

    expect(((await response.json()) as { config: { overrides: unknown } }).config.overrides).toEqual({})
  })

  test('refuses an experiment that names a condition that is not there, with its path', async () => {
    const response = await put({
      config: {
        experiments: [{ key: 'k', conditionIds: ['nobody'], arms: [{ variant: 'a', percent: { min: 0, max: 100 } }] }],
      },
    })

    expect(response.status).toBe(400)
    expect(await response.text()).toContain('experiments[0].conditionIds[0]')
  })

  test('says, and still publishes, when two experiments change the same leaf', async () => {
    const off = (key: string) => ({
      key,
      arms: [
        { variant: 'off', percent: { min: 0, max: 100 }, overrides: { 'store.placements.shelf_flyer.enabled': false } },
      ],
    })

    const response = await put({ config: { experiments: [off('first'), off('second')] } })
    const body = (await response.json()) as { warnings: { message: string }[] }

    expect(response.status).toBe(200)
    expect(body.warnings.map(({ message }) => message)).toEqual([
      expect.stringContaining('the later in the list, wins'),
    ])
  })
})

describe('a stored contract fixture published and then served', () => {
  type Case = { facts: ConfigFacts; at: string; served: unknown }
  const documents = Object.keys(TEST_STORED_FIXTURES)
    .filter((name) => !name.endsWith('.cases.json'))
    .sort()
  const read = (name: string): unknown => JSON.parse(TEST_STORED_FIXTURES[name] ?? 'null')

  test('the fixtures are found', () => {
    expect(documents).toEqual(['served-shape.json', 'targeted.json'])
  })

  test.each(documents)('%s serves each case as its cases say', async (name) => {
    await RemoteConfigService.from(env).publish(read(name), { actor: 'test' })
    const cases = read(name.replace(/\.json$/, '.cases.json')) as Case[]

    vi.useFakeTimers({ toFake: ['Date'] })
    try {
      for (const { facts, at, served } of cases) {
        vi.setSystemTime(new Date(at))
        expect(await (await get(headersOf(facts))).json()).toEqual(served)
      }
    } finally {
      vi.useRealTimers()
    }
  })
})
