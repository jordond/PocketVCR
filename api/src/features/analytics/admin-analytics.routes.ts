import {
  AdminAnalyticsMetric,
  AdminAnalyticsParam,
  AdminAnalyticsQuery,
  AnalyticsKvPrefix,
  type AnalyticsMetricId,
  AnalyticsMetrics,
} from '@pocketvcr/shared'
import { Hono } from 'hono'
import type { AdminEnv } from '../../env'
import { logFailure } from '../../lib/log'
import { RcChartsReader, revenueCatCredentials } from '../../lib/revenuecat-charts'
import { parseOr400, query } from '../../validate'
import { MetricQueries, MetricUnavailable } from './metrics'
import { type MetricWindow, windowOf } from './analytics.window'

/**
 * Time a computed metric is served from KV, so a page view does not scan the events.
 */
const MetricTtlSeconds = 15 * 60

export const metricKey = (metricId: AnalyticsMetricId, { current, platform }: MetricWindow): string =>
  `${AnalyticsKvPrefix}${metricId}:${platform}:${current.start}:${current.end}`

const warn = (message: string, err: unknown) => logFailure('warn', message, err)

/**
 * Reads the metric kept in KV, or null. A failed or unreadable read counts as a miss.
 */
async function cached(kv: KVNamespace, key: string): Promise<AdminAnalyticsMetric | null> {
  try {
    const kept = await kv.get(key, 'json')
    const parsed = AdminAnalyticsMetric.safeParse(kept)
    return parsed.success ? parsed.data : null
  } catch (err) {
    warn('analytics cache read failed', err)
    return null
  }
}

/**
 * `GET /v1/admin/analytics/:metricId?range=&platform=&refresh=`, behind `requireAdmin` on the
 * `AdminApi` entrypoint only. Computes one metric of the dashboard's Analytics pages from the usage
 * counts in D1 `pocketvcr-analytics` and keeps it in KV for `MetricTtlSeconds`, so opening a page
 * does not scan the events again. Answers 400 for an unknown metric, range or platform.
 *
 * Erasing an analytics ID's rows and the 25-month prune both delete events, so a past day's number
 * can fall after the fact, and a cached metric lags until it expires.
 */
export const adminAnalyticsRoutes = new Hono<AdminEnv>().get('/:metricId', async (c) => {
  const { metricId } = parseOr400(AdminAnalyticsParam, c.req.param())
  const asked = query(c, AdminAnalyticsQuery)
  const now = Date.now()
  const window = windowOf(asked.range, asked.platform, now)
  const key = metricKey(metricId, window)
  if (!asked.refresh) {
    const hit = await cached(c.env.CONFIG, key)
    if (hit !== null && hit.kind !== 'not_connected' && hit.kind !== 'unavailable')
      return c.json({ ...hit, cached: true })
  }
  const credentials = AnalyticsMetrics[metricId].source === 'revenuecat' ? revenueCatCredentials(c.env) : null
  let body: AdminAnalyticsMetric
  try {
    const payload = await MetricQueries[metricId]({
      db: c.env.ANALYTICS,
      window,
      revenuecat: credentials === null ? null : new RcChartsReader(credentials),
    })
    body = AdminAnalyticsMetric.parse({ ...payload, metricId, generatedAt: now, cached: false, window: window.current })
  } catch (error) {
    if (!(error instanceof MetricUnavailable)) throw error
    // Never cached, so the next view asks RevenueCat again.
    return c.json({ kind: error.kind, metricId, reason: error.reason } satisfies AdminAnalyticsMetric)
  }
  c.executionCtx.waitUntil(
    c.env.CONFIG.put(key, JSON.stringify(body), { expirationTtl: MetricTtlSeconds }).catch((err: unknown) =>
      warn('analytics cache write failed', err),
    ),
  )
  return c.json(body)
})
