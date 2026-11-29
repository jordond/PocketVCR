// Tests the RevenueCat charts reader against fixtures, with `fetch` stubbed, so nothing is sent.
import { describe, expect, test } from 'vitest'
import { json, stubFetch } from '../test/rc-fetch'
import {
  Nov19,
  optionsWith,
  PurchasesSplit,
  PurchasesUnsplit,
  RateLimited,
  RevenueSplit,
  UnsupportedSegment,
} from '../test/revenuecat-charts-responses'
import { RcChart, RcChartsError, RcChartsReader } from './revenuecat-charts'

const credentials = { apiKey: 'sk_test_not_a_real_key', projectId: 'proj1ab2c3d4' }
const days = { from: '2026-11-19', to: '2026-11-20' }

const recordingSleep = () => {
  const waits: number[] = []
  return { waits, sleep: async (ms: number) => void waits.push(ms) }
}

const failure = (promise: Promise<unknown>) =>
  promise.then(
    () => undefined,
    (error: unknown) => error,
  )

describe('RcChartsReader', () => {
  test('asks for a daily USD chart with the key as a bearer, the segment and the filters in the query', async () => {
    const { fetchImpl, calls } = stubFetch(json(PurchasesSplit))
    const filters = [{ name: 'country', values: ['US', 'CA'] }]

    await new RcChartsReader(credentials, fetchImpl).totals(RcChart.Purchases, days, { segment: 'exp_flyer', filters })

    expect(calls).toHaveLength(1)
    const [{ url, authorization }] = calls as [(typeof calls)[number]]
    expect(`${url.origin}${url.pathname}`).toBe(
      'https://api.revenuecat.com/v2/projects/proj1ab2c3d4/charts/non-subscription_purchases',
    )
    expect(Object.fromEntries(url.searchParams)).toEqual({
      start_date: '2026-11-19',
      end_date: '2026-11-20',
      resolution: '0',
      currency: 'USD',
      segment: 'exp_flyer',
      filters: JSON.stringify(filters),
    })
    expect(authorization).toBe('Bearer sk_test_not_a_real_key')
  })

  test('sends no segment or filters when none is asked for', async () => {
    const { fetchImpl, calls } = stubFetch(json(PurchasesUnsplit))

    const totals = await new RcChartsReader(credentials, fetchImpl).totals(RcChart.Purchases, days)

    expect([...(calls[0]?.url.searchParams.keys() ?? [])]).toEqual(['start_date', 'end_date', 'resolution', 'currency'])
    expect(totals).toEqual({ segments: [], other: 0, total: 7, incompleteFrom: '2026-11-20' })
  })

  test("sums a split chart by segment, RevenueCat's Other apart and its total row not counted again", async () => {
    const { fetchImpl } = stubFetch(json(PurchasesSplit))

    const totals = await new RcChartsReader(credentials, fetchImpl).totals(RcChart.Purchases, days, { segment: 's' })

    expect(totals).toEqual({
      segments: [
        { id: null, name: 'control', value: 5 },
        { id: null, name: 'test', value: 5 },
        { id: null, name: 'old', value: 1 },
      ],
      other: 1,
      total: 12,
      incompleteFrom: '2026-11-20',
    })
  })

  test('names a segment by both its id and its display name', async () => {
    const withIds = {
      ...PurchasesSplit,
      segments: PurchasesSplit.segments.map((each, at) => ({ ...each, id: `seg_${at}` })),
    }
    const { fetchImpl } = stubFetch(json(withIds))

    const totals = await new RcChartsReader(credentials, fetchImpl).totals(RcChart.Purchases, days, { segment: 's' })

    expect(totals.segments.slice(0, 2)).toEqual([
      { id: 'seg_0', name: 'control', value: 5 },
      { id: 'seg_1', name: 'test', value: 5 },
    ])
  })

  test('reads the measure it names, and the first when none is named so', async () => {
    const { fetchImpl } = stubFetch(json(RevenueSplit))
    const reader = new RcChartsReader(credentials, fetchImpl)

    const revenue = await reader.totals(RcChart.Revenue, days, { segment: 's' }, 'transactions')
    expect(revenue.segments).toEqual([
      { id: null, name: 'control', value: 5 },
      { id: null, name: 'test', value: 5 },
    ])
    const first = await reader.totals(RcChart.Revenue, days, { segment: 's' }, 'no_such_measure')
    expect(first.segments[0]?.value).toBeCloseTo(14.95)
  })

  test("takes a value's segment by name too", async () => {
    const named = {
      ...PurchasesUnsplit,
      values: [
        { cohort: Nov19, measure: 0, value: 2, incomplete: false, segment: 'control' },
        { cohort: Nov19, measure: 0, value: null, incomplete: false, segment: 'test' },
      ],
    }
    const { fetchImpl } = stubFetch(json(named))

    const totals = await new RcChartsReader(credentials, fetchImpl).totals(RcChart.Purchases, days, { segment: 's' })

    expect(totals.segments).toEqual([
      { id: null, name: 'control', value: 2 },
      { id: null, name: 'test', value: 0 },
    ])
  })

  test.each([
    ['in milliseconds', Nov19 * 1000],
    ['far out of range', 1e13],
    ['not whole', Nov19 + 0.5],
    ['before 2000', 0],
  ])('refuses a cohort %s as unreadable, never a RangeError', async (_, cohort) => {
    const odd = { ...PurchasesUnsplit, values: [{ cohort, measure: 0, value: 1, incomplete: true }] }
    const { fetchImpl } = stubFetch(json(odd))

    await expect(new RcChartsReader(credentials, fetchImpl).totals(RcChart.Purchases, days)).rejects.toMatchObject({
      reason: 'unreadable',
    })
  })

  test('lists the segments a chart offers, skipping an entry it cannot read', async () => {
    const options = optionsWith('country', 'exp_flyer')
    const { fetchImpl, calls } = stubFetch(json({ ...options, segments: [...options.segments, 'junk', { name: 1 }] }))

    const segments = await new RcChartsReader(credentials, fetchImpl).segments(RcChart.Purchases)

    expect(calls[0]?.url.pathname).toBe('/v2/projects/proj1ab2c3d4/charts/non-subscription_purchases/options')
    expect(segments).toEqual([
      { id: 'country', displayName: 'country' },
      { id: 'exp_flyer', displayName: 'exp_flyer' },
    ])
  })

  test("gives a 400 that names the segment as segment_refused, with RevenueCat's message", async () => {
    const { fetchImpl } = stubFetch(json(UnsupportedSegment, 400))

    const error = await failure(
      new RcChartsReader(credentials, fetchImpl).totals(RcChart.Purchases, days, { segment: 'exp_flyer' }),
    )

    expect(error).toBeInstanceOf(RcChartsError)
    expect(error).toMatchObject({ status: 400, reason: 'segment_refused', message: UnsupportedSegment.message })
  })

  test('gives any other 400 as bad_request, split or not', async () => {
    const badDate = { object: 'error', type: 'parameter_error', message: 'end_date must not be before start_date' }
    for (const query of [{ segment: 'exp_flyer' }, {}]) {
      const { fetchImpl } = stubFetch(json(badDate, 400))
      await expect(
        new RcChartsReader(credentials, fetchImpl).totals(RcChart.Purchases, days, query),
      ).rejects.toMatchObject({ status: 400, reason: 'bad_request' })
    }
  })

  test.each([401, 403])('gives a %i as unauthorized', async (status) => {
    const { fetchImpl } = stubFetch(json({ object: 'error', message: 'Invalid API key.' }, status))

    await expect(new RcChartsReader(credentials, fetchImpl).segments(RcChart.Purchases)).rejects.toMatchObject({
      status,
      reason: 'unauthorized',
    })
  })

  test('waits out a short Retry-After on a 429 and tries once more', async () => {
    const { fetchImpl, calls } = stubFetch(json(RateLimited, 429, { 'retry-after': '2' }), json(PurchasesUnsplit))
    const { waits, sleep } = recordingSleep()

    const totals = await new RcChartsReader(credentials, fetchImpl, sleep).totals(RcChart.Purchases, days)

    expect(totals.total).toBe(7)
    expect(calls).toHaveLength(2)
    expect(waits).toEqual([2_000])
  })

  test('gives a second 429 as rate_limited, without a third try', async () => {
    const { fetchImpl, calls } = stubFetch(json(RateLimited, 429, { 'retry-after': '1' }))
    const { waits, sleep } = recordingSleep()

    await expect(
      new RcChartsReader(credentials, fetchImpl, sleep).totals(RcChart.Purchases, days),
    ).rejects.toMatchObject({ status: 429, reason: 'rate_limited', retryAfterSeconds: 1 })
    expect(calls).toHaveLength(2)
    expect(waits).toEqual([1_000])
  })

  test('gives a 429 with a long Retry-After, or none, as rate_limited at once', async () => {
    for (const headers of [{ 'retry-after': '30' }, {}]) {
      const { fetchImpl, calls } = stubFetch(json(RateLimited, 429, headers))
      const { waits, sleep } = recordingSleep()

      const error = await failure(new RcChartsReader(credentials, fetchImpl, sleep).totals(RcChart.Purchases, days))

      expect(error).toMatchObject({ reason: 'rate_limited' })
      expect(calls).toHaveLength(1)
      expect(waits).toEqual([])
    }
  })

  test('gives a request that never answered, a timeout among them, as upstream with status 0', async () => {
    const { fetchImpl } = stubFetch(() => {
      throw Object.assign(new Error('The operation was aborted due to timeout'), { name: 'TimeoutError' })
    })

    await expect(new RcChartsReader(credentials, fetchImpl).totals(RcChart.Purchases, days)).rejects.toMatchObject({
      status: 0,
      reason: 'upstream',
      message: 'RC chart request failed: TimeoutError',
    })
  })

  test('gives an empty 502 as upstream with its status', async () => {
    const { fetchImpl } = stubFetch(() => new Response(null, { status: 502 }))

    await expect(new RcChartsReader(credentials, fetchImpl).totals(RcChart.Purchases, days)).rejects.toMatchObject({
      status: 502,
      reason: 'upstream',
    })
  })

  test('gives an answer that has drifted from the shape it reads as upstream', async () => {
    const drifted = [
      { ...PurchasesUnsplit, values: [[Nov19, 3]] },
      { ...PurchasesUnsplit, values: undefined },
      { ...PurchasesSplit, segments: [] },
      'not json at all',
    ]
    for (const body of drifted) {
      const { fetchImpl } = stubFetch(json(body))
      const error = await failure(
        new RcChartsReader(credentials, fetchImpl).totals(RcChart.Purchases, days, { segment: 's' }),
      )
      expect(error).toMatchObject({ reason: 'unreadable' })
    }
    const { fetchImpl } = stubFetch(json({ object: 'chart_options', segments: 'country' }))
    await expect(new RcChartsReader(credentials, fetchImpl).segments(RcChart.Purchases)).rejects.toMatchObject({
      reason: 'unreadable',
    })
  })
})
