// Tests GET /v1/admin/experiments/:key/results against the local KV and D1, with `fetch`
// stubbed, so no test sends anything to RevenueCat. Without a key the route goes through the
// real AdminApi entrypoint. With one it goes through the admin app over the same bindings plus a
// made-up key and project.
import { AdminExperimentResults, AdminHeader } from '@pocketvcr/shared'
import { env, exports } from 'cloudflare:workers'
import { afterEach, beforeEach, describe, expect, test, vi } from 'vitest'
import { adminApp } from '../../index'
import { chartOf, json, routeFetch } from '../../test/rc-fetch'
import {
  CustomersSplit,
  optionsWith,
  PurchasesSplit,
  RateLimited,
  RevenueSplit,
  UnsupportedSegment,
} from '../../test/revenuecat-charts-responses'
import { DayMs, utcDay } from '../../lib/time'
import { ResultsKey } from './experiment-results.cache'

const firstPublished = Date.now() - 3 * DayMs

const headers = {
  'cf-connecting-ip': '192.0.2.60',
  [AdminHeader.InternalSecret]: env.INTERNAL_API_SECRET,
  [AdminHeader.Actor]: 'ops@pocketvcr.com',
}

const connected = { ...env, REVENUECAT_API_KEY: 'sk_test_not_a_real_key', REVENUECAT_PROJECT_ID: 'proj1ab2c3d4' }

/**
 * Calls through the admin app with RevenueCat "connected". `bindings` overrides any binding.
 */
const call = (path: string, bindings: Partial<Cloudflare.Env> = {}) =>
  Promise.resolve(adminApp.request(path, { headers }, { ...connected, ...bindings }))

const results = async (response: Response) => {
  expect(response.status).toBe(200)
  return AdminExperimentResults.parse(await response.json())
}

/**
 * Publishes a version carrying `experiments`, as a row of the history published at `at`.
 */
const publish = (experiments: unknown[], at = firstPublished) =>
  env.DB.prepare('INSERT INTO remote_config (data, actor, note, created_at) VALUES (?, ?, ?, ?)')
    .bind(JSON.stringify({ schema: 1, experiments }), 'cli:me', null, at)
    .run()

const flyer = (variants = ['control', 'test']) => ({
  key: 'flyer',
  arms: variants.map((variant, at) => ({ variant, percent: { min: at * 50, max: at * 50 + 50 } })),
})

const allCharts = {
  options: json(optionsWith('country', 'exp_flyer')),
  'non-subscription_purchases': json(PurchasesSplit),
  revenue: json(RevenueSplit),
  customers_new: json(CustomersSplit),
}

const stub = (routes: Parameters<typeof routeFetch>[0] = allCharts) => {
  const stubbed = routeFetch(routes)
  vi.stubGlobal('fetch', stubbed.fetchImpl)
  return stubbed
}

const path = '/v1/admin/experiments/flyer/results'

/**
 * Lists the answers kept for `flyer`, whatever the window and the arms: `ok` ones (`exp`)
 * or failures (`fail`).
 */
const kept = async (kind: 'exp' | 'fail' = 'exp') => (await env.CONFIG.list({ prefix: `results:${kind}:flyer:` })).keys

/**
 * Returns the seconds from now that the one answer of `kind` kept for `flyer` is held.
 */
const holds = async (kind: 'exp' | 'fail' = 'exp') => {
  const [only, ...rest] = await kept(kind)
  expect(rest).toEqual([])
  return (only?.expiration ?? 0) - Date.now() / 1000
}

beforeEach(async () => {
  await publish([flyer()])
})

afterEach(() => {
  vi.unstubAllGlobals()
  vi.restoreAllMocks()
})

describe('GET /v1/admin/experiments/:key/results', () => {
  test('without a RevenueCat key or project, answers not_connected through the entrypoint and sends nothing', async () => {
    const { calls } = stub()

    const response = await exports.AdminApi.fetch(new Request(`https://api.internal${path}`, { headers }))
    const body = await results(response)

    expect(body).toMatchObject({
      state: 'not_connected',
      window: { from: utcDay(firstPublished), to: utcDay(Date.now()) },
      arms: [],
      other: null,
      cached: false,
    })
    expect(calls).toEqual([])
    for (const blank of [{ REVENUECAT_API_KEY: ' ' }, { REVENUECAT_PROJECT_ID: '' }]) {
      expect((await results(await call(path, blank))).state).toBe('not_connected')
    }
    expect(calls).toEqual([])
  })

  test('reads purchases, revenue and new customers per arm, one call after another, and keeps the rest as other', async () => {
    const { calls } = stub()

    const body = await results(await call(path))

    expect(calls.map(chartOf)).toEqual(['options', 'non-subscription_purchases', 'revenue', 'customers_new'])
    expect(calls.slice(1).map(({ url }) => url.searchParams.get('segment'))).toEqual([
      'exp_flyer',
      'exp_flyer',
      'exp_flyer',
    ])
    expect(calls[1]?.url.searchParams.get('start_date')).toBe(utcDay(firstPublished))
    expect(body.state).toBe('ok')
    expect(body.arms.map(({ variant, purchases, customers }) => ({ variant, purchases, customers }))).toEqual([
      { variant: 'control', purchases: 5, customers: 90 },
      { variant: 'test', purchases: 5, customers: 100 },
    ])
    expect(body.arms[0]?.revenue).toBeCloseTo(14.95)
    expect(body.other).toEqual({ purchases: 2, revenue: 0, customers: 0 })
    expect(body.incompleteFrom).toBe('2026-11-20')
    expect(body.cached).toBe(false)
  })

  test('maps the series to the arms of the newest version that carried the experiment, in their order', async () => {
    await publish([flyer(['test', 'control', 'new'])], Date.now())
    stub()

    const body = await results(await call(path))

    expect(body.arms.map(({ variant, purchases }) => [variant, purchases])).toEqual([
      ['test', 5],
      ['control', 5],
      ['new', 0],
    ])
    expect(body.window.from).toBe(utcDay(firstPublished))
  })

  test('serves a second view from the cache, without a call', async () => {
    const { calls } = stub()
    const first = await results(await call(path))

    const second = await results(await call(path))

    expect(calls).toHaveLength(4)
    expect(second).toEqual({ ...first, cached: true })
    expect(await kept()).toHaveLength(1)
  })

  test('is not served the old mapping after a publish renames or adds an arm', async () => {
    const { calls } = stub()
    await results(await call(path))

    await publish([flyer(['control', 'test', 'third'])], Date.now())
    const after = await results(await call(path))

    expect(after.cached).toBe(false)
    expect(after.arms.map(({ variant }) => variant)).toEqual(['control', 'test', 'third'])
    expect(calls).toHaveLength(7)
    expect(await kept()).toHaveLength(2)
  })

  test('maps a segment to its arm by display name when RevenueCat gives the segment an id of its own', async () => {
    const withIds = {
      ...PurchasesSplit,
      segments: PurchasesSplit.segments.map((each, at) => ({ ...each, id: `seg_${at}` })),
    }
    stub({ ...allCharts, 'non-subscription_purchases': json(withIds) })

    const body = await results(await call(path))

    expect(body.state).toBe('ok')
    expect(body.arms.map(({ variant, purchases }) => [variant, purchases])).toEqual([
      ['control', 5],
      ['test', 5],
    ])
  })

  test('answers unmatched, not ok, when purchases split but under no value that is an arm', async () => {
    vi.spyOn(console, 'warn').mockImplementation(() => undefined)
    const stranger = {
      ...PurchasesSplit,
      segments: PurchasesSplit.segments.map((each, at) => ({ ...each, display_name: `value_${at}` })),
    }
    stub({ ...allCharts, 'non-subscription_purchases': json(stranger) })

    const body = await results(await call(path))

    expect(body).toMatchObject({ state: 'unmatched', arms: [], other: null })
  })

  test('answers ok, all of it in no arm, when the purchases sit in one segment that is no arm, the "no value" one', async () => {
    const none = {
      ...PurchasesSplit,
      segments: [{ ...PurchasesSplit.segments[0], display_name: '(none)' }],
      values: PurchasesSplit.values.filter((each) => each.segment === 0).map((each) => ({ ...each, value: 3 })),
    }
    stub({ ...allCharts, 'non-subscription_purchases': json(none) })

    const body = await results(await call(path))

    expect(body.state).toBe('ok')
    expect(body.arms.map(({ variant, purchases }) => [variant, purchases])).toEqual([
      ['control', 0],
      ['test', 0],
    ])
    expect(body.other?.purchases).toBe(6)
  })

  test('matches display names before ids, so a positional id is never taken for an all-digit variant', async () => {
    await publish([{ ...flyer(['1', '2']) }], Date.now())
    const digits = {
      ...PurchasesSplit,
      segments: [
        { ...PurchasesSplit.segments[0], id: '0', display_name: '1' },
        { ...PurchasesSplit.segments[1], id: '1', display_name: '2' },
      ],
      values: PurchasesSplit.values.filter((each) => (each.segment ?? 9) < 2),
    }
    stub({ ...allCharts, 'non-subscription_purchases': json(digits) })

    const body = await results(await call(path))

    expect(body.arms.map(({ variant, purchases }) => [variant, purchases])).toEqual([
      ['1', 5],
      ['2', 5],
    ])
    // The revenue and customers fixtures split by other names, so only purchases are checked here.
    expect(body.other?.purchases ?? 0).toBe(0)
  })

  test.each([
    ['rate_limited', json(RateLimited, 429, { 'retry-after': '40' })],
    ['upstream', () => new Response(null, { status: 503 })],
  ] as const)(
    'never writes a %s refresh over a kept ok: it serves the copy and says the refresh failed',
    async (state, failing) => {
      vi.spyOn(console, 'warn').mockImplementation(() => undefined)
      const good = stub()
      const first = await results(await call(`${path}?from=2026-11-01&to=2026-11-10`))
      const okHold = await holds()
      vi.unstubAllGlobals()
      const bad = stub({ ...allCharts, 'non-subscription_purchases': failing })

      const refreshed = await results(await call(`${path}?from=2026-11-01&to=2026-11-10&refresh=1`))
      const later = await results(await call(`${path}?from=2026-11-01&to=2026-11-10`))

      for (const answer of [refreshed, later]) {
        expect(answer).toMatchObject({ state: 'ok', arms: first.arms, fetchedAt: first.fetchedAt, cached: true })
        expect(answer.refreshFailed).toMatchObject({ state })
      }
      expect(bad.calls.map(chartOf)).toEqual(['options', 'non-subscription_purchases'])
      expect(good.calls).toHaveLength(4)
      expect(await holds()).toBeGreaterThan(okHold - 5)
      expect(await kept('fail')).toHaveLength(1)
    },
  )

  test('holds an answer with an incomplete day an hour, even for a window of past days', async () => {
    stub()

    await results(await call(`${path}?from=2026-11-01&to=2026-11-10`))

    expect(await holds()).toBeLessThanOrEqual(3_600)
  })

  test('holds a finished window with every day complete for a day', async () => {
    const complete = {
      ...PurchasesSplit,
      values: PurchasesSplit.values.map((each) => ({ ...each, incomplete: false })),
    }
    stub({ ...allCharts, 'non-subscription_purchases': json(complete) })

    await results(await call(`${path}?from=2026-11-01&to=2026-11-10`))

    expect(await holds()).toBeGreaterThan(3_600)
  })

  test('reads again on a refresh, which skips the cached segments too, and refuses a second within a minute', async () => {
    const { calls } = stub()
    await results(await call(path))

    const refreshed = await results(await call(`${path}?refresh=1`))
    expect(refreshed).toMatchObject({ cached: false, refreshLimited: false })
    expect(calls.map(chartOf).slice(4)).toEqual(['options', 'non-subscription_purchases', 'revenue', 'customers_new'])

    const limited = await results(await call(`${path}?refresh=1`))
    expect(limited).toMatchObject({ cached: true, refreshLimited: true })
    expect(calls).toHaveLength(8)
    expect(await env.CONFIG.get(ResultsKey.refresh('flyer'))).not.toBeNull()
  })

  test('keeps the segments a day, so the next window costs no options call', async () => {
    const { calls } = stub()
    await results(await call(path))

    await results(await call(`${path}?from=${utcDay(firstPublished - DayMs)}`))

    expect(calls.map(chartOf).slice(4)).toEqual(['non-subscription_purchases', 'revenue', 'customers_new'])
  })

  test('answers no_segment when the attribute is not offered, logs what was, and holds it an hour', async () => {
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => undefined)
    const { calls } = stub({ ...allCharts, options: json(optionsWith('country', 'store')) })

    const body = await results(await call(path))

    expect(body).toMatchObject({ state: 'no_segment', arms: [], other: null })
    expect(calls.map(chartOf)).toEqual(['options'])
    expect(warn).toHaveBeenCalledWith({
      message: 'RevenueCat offers no segment for the attribute',
      attribute: 'exp_flyer',
      offered: ['country', 'store'],
    })
    expect(JSON.stringify(warn.mock.calls)).not.toContain('sk_test')
    expect(await holds('fail')).toBeGreaterThan(3_500)
    expect(await holds('fail')).toBeLessThanOrEqual(3_600)
    const again = await results(await call(path))
    expect(again).toMatchObject({ state: 'no_segment', cached: true })
    expect(calls).toHaveLength(1)
  })

  test('answers no_segment when the purchases chart refuses the segment it offered', async () => {
    vi.spyOn(console, 'warn').mockImplementation(() => undefined)
    stub({ ...allCharts, 'non-subscription_purchases': json(UnsupportedSegment, 400) })

    expect((await results(await call(path))).state).toBe('no_segment')
  })

  test('answers upstream, not no_segment, for a 400 that does not name the segment', async () => {
    vi.spyOn(console, 'warn').mockImplementation(() => undefined)
    const badDate = json({ object: 'error', type: 'parameter_error', message: 'start_date is out of range' }, 400)
    for (const routes of [{ 'non-subscription_purchases': badDate }, { revenue: badDate }]) {
      await env.CONFIG.delete((await kept('fail'))[0]?.name ?? 'none')
      stub({ ...allCharts, ...routes })
      expect((await results(await call(path))).state).toBe('upstream')
    }
  })

  test('answers ok with null revenue and customers when only those charts refuse the segment', async () => {
    stub({ ...allCharts, revenue: json(UnsupportedSegment, 400), customers_new: json(UnsupportedSegment, 400) })

    const body = await results(await call(path))

    expect(body.state).toBe('ok')
    expect(body.arms[0]).toEqual({ variant: 'control', purchases: 5, revenue: null, customers: null })
    expect(body.other).toEqual({ purchases: 2, revenue: null, customers: null })
  })

  test('answers ok with "not split" revenue when only the revenue chart is unreadable', async () => {
    vi.spyOn(console, 'warn').mockImplementation(() => undefined)
    stub({ ...allCharts, revenue: json({ ...RevenueSplit, values: 'drifted' }) })

    const body = await results(await call(path))

    expect(body.state).toBe('ok')
    expect(body.arms[0]).toMatchObject({ variant: 'control', purchases: 5, revenue: null, customers: 90 })
  })

  test.each([
    ['unauthorized', { options: json({ message: 'Invalid API key.' }, 401) }, ['options'], 300],
    [
      'rate_limited',
      { 'non-subscription_purchases': json(RateLimited, 429, { 'retry-after': '40' }) },
      ['options', 'non-subscription_purchases'],
      60,
    ],
    [
      'rate_limited',
      { 'non-subscription_purchases': json(RateLimited, 429, { 'retry-after': '200' }) },
      ['options', 'non-subscription_purchases'],
      200,
    ],
    [
      'upstream',
      { revenue: () => new Response('<html>', { status: 503 }) },
      ['options', 'non-subscription_purchases', 'revenue'],
      60,
    ],
  ] as const)(
    'answers %s, stops at the refusal, and holds it so the next view calls nothing',
    async (state, routes, asked, hold) => {
      vi.spyOn(console, 'warn').mockImplementation(() => undefined)
      const { calls } = stub({ ...allCharts, ...routes })

      const body = await results(await call(path))

      expect(body).toMatchObject({ state, arms: [], other: null, cached: false })
      expect(body.retryAfterSeconds).toBe(state === 'rate_limited' ? (hold === 200 ? 200 : 40) : null)
      expect(calls.map(chartOf)).toEqual(asked)
      expect(await holds('fail')).toBeGreaterThan(hold - 5)
      expect(await holds('fail')).toBeLessThanOrEqual(hold)
      const again = await results(await call(path))
      expect(again).toMatchObject({ state, cached: true, refreshLimited: false })
      expect(calls).toHaveLength(asked.length)
    },
  )

  test('makes one call for five refreshes in a minute while RevenueCat fails, each later one the held answer', async () => {
    vi.spyOn(console, 'warn').mockImplementation(() => undefined)
    const { calls } = stub({ ...allCharts, 'non-subscription_purchases': () => new Response(null, { status: 503 }) })

    const answers = []
    for (let i = 0; i < 5; i++) answers.push(await results(await call(`${path}?refresh=1`)))

    expect(calls.map(chartOf)).toEqual(['options', 'non-subscription_purchases'])
    expect(answers[0]).toMatchObject({ state: 'upstream', cached: false, refreshLimited: false })
    for (const later of answers.slice(1)) {
      expect(later).toMatchObject({ state: 'upstream', cached: true, refreshLimited: true })
    }
  })

  test('answers a limited refresh with nothing kept without calling', async () => {
    const { calls } = stub()
    await env.CONFIG.put(ResultsKey.refresh('flyer'), '1', { expirationTtl: 60 })

    const body = await results(await call(`${path}?refresh=1`))

    expect(body).toMatchObject({ state: 'rate_limited', retryAfterSeconds: 60, cached: false, refreshLimited: true })
    expect(calls).toEqual([])
  })

  test('answers 404 for a key never published, and 400 for a bad key or window, with no call', async () => {
    const { calls } = stub()

    expect((await call('/v1/admin/experiments/never/results')).status).toBe(404)
    expect((await call('/v1/admin/experiments/Not%20a%20key/results')).status).toBe(400)
    expect((await call(`${path}?from=2026-11-20&to=2026-11-10`)).status).toBe(400)
    expect((await call(`${path}?from=yesterday`)).status).toBe(400)
    expect((await call(`${path}?segment=country`)).status).toBe(400)
    expect(calls).toEqual([])
  })

  test('refuses a request without the internal secret', async () => {
    const response = await exports.AdminApi.fetch(new Request(`https://api.internal${path}`))

    expect(response.status).toBe(401)
  })
})

describe('the public handler', () => {
  test('cannot reach the results route, whatever the request carries', async () => {
    const { calls } = stub()

    for (const target of [path, `${path}?refresh=1`, '/v1/admin/experiments', '/v1/experiments/flyer/results']) {
      const response = await exports.default.fetch(new Request(`https://api.pocketvcr.com${target}`, { headers }))
      expect(response.status).toBe(404)
    }
    expect(calls).toEqual([])
  })
})
