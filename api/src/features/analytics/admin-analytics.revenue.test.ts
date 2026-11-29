// Tests revenue.totals with RevenueCat connected. It is the one metric not read from
// D1. `fetch` is stubbed.
import { AdminHeader, type AnalyticsTilesBody } from '@pocketvcr/shared'
import { createExecutionContext, waitOnExecutionContext } from 'cloudflare:test'
import { env } from 'cloudflare:workers'
import { afterEach, beforeEach, describe, expect, test, vi } from 'vitest'
import { adminApp } from '../../index'
import { chartOf, json, routeFetch } from '../../test/rc-fetch'
import { CustomersSplit, PurchasesUnsplit, RevenueSplit } from '../../test/revenuecat-charts-responses'

/**
 * Noon UTC on a Wednesday.
 */
const Now = Date.UTC(2026, 10, 25, 12)

const secret = env.INTERNAL_API_SECRET

const connected = { ...env, REVENUECAT_API_KEY: 'sk_test_not_a_real_key', REVENUECAT_PROJECT_ID: 'proj1ab2c3d4' }

async function totals<T>(search = ''): Promise<T> {
  const context = createExecutionContext()
  const response = await adminApp.request(
    `/v1/admin/analytics/revenue.totals${search}`,
    { headers: { [AdminHeader.InternalSecret]: secret } },
    connected,
    context,
  )
  await waitOnExecutionContext(context)
  expect(response.status, await response.clone().text()).toBe(200)
  return (await response.json()) as T
}

const cachedKeys = async () => (await env.CONFIG.list({ prefix: 'analytics:' })).keys

beforeEach(() => {
  vi.useFakeTimers({ now: Now, toFake: ['Date'] })
})

afterEach(() => {
  vi.useRealTimers()
  vi.unstubAllGlobals()
})

describe('revenue.totals, connected', () => {
  test('reads revenue, purchases and new customers for the window and the one before, and caches them', async () => {
    const stubbed = routeFetch({
      revenue: json(RevenueSplit),
      'non-subscription_purchases': json(PurchasesUnsplit),
      customers_new: json(CustomersSplit),
    })
    vi.stubGlobal('fetch', stubbed.fetchImpl)

    const body = await totals<AnalyticsTilesBody>('?range=7d')
    const tile = (key: string) => body.tiles.find((each) => each.key === key)

    expect(body.tiles.map((each) => [each.key, each.unit])).toEqual([
      ['revenue', 'usd'],
      ['purchases', 'count'],
      ['new_customers', 'count'],
    ])
    expect(tile('revenue')?.value).toBeCloseTo(29.9)
    expect(tile('purchases')).toMatchObject({ value: 7, previous: 7 })
    expect(tile('new_customers')).toMatchObject({ value: 190, previous: 190 })
    // One after another, each chart's window before the one before it.
    expect(stubbed.calls.map(chartOf)).toEqual([
      'revenue',
      'revenue',
      'non-subscription_purchases',
      'non-subscription_purchases',
      'customers_new',
      'customers_new',
    ])
    expect(stubbed.calls[0]?.url.searchParams.get('start_date')).toBe('2026-11-19')
    expect(stubbed.calls[0]?.url.searchParams.get('end_date')).toBe('2026-11-25')
    expect(stubbed.calls[1]?.url.searchParams.get('start_date')).toBe('2026-11-12')
    expect(stubbed.calls[1]?.url.searchParams.get('end_date')).toBe('2026-11-18')
    expect(await cachedKeys()).toHaveLength(1)
  })

  test('is unavailable when RevenueCat refuses, and that answer is never cached', async () => {
    vi.stubGlobal(
      'fetch',
      routeFetch({ revenue: json({ object: 'error', message: 'Invalid API key.' }, 401) }).fetchImpl,
    )

    const body = await totals<{ kind: string; metricId: string; reason?: string }>()

    expect(body).toMatchObject({ kind: 'unavailable', metricId: 'revenue.totals' })
    expect(body.reason).toBeTypeOf('string')
    expect(await cachedKeys()).toEqual([])
  })
})
