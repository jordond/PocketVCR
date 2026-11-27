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
import { RcChartsReader } from '../../lib/revenuecat-charts'
import { parseOr400, query } from '../../validate'
import { credentialsOf } from '../results/experiment-results.routes'
import { Metrics, MetricUnavailable } from './analytics.metrics'
import { type MetricWindow, windowOf } from './analytics.window'

/** How long a computed metric is answered from KV. A page view is then not a scan of the events. */
export const MetricTtlSeconds = 15 * 60

/** The KV key of one metric over one window on one platform. */
export const metricKey = (metricId: AnalyticsMetricId, { current, platform }: MetricWindow): string =>
  `${AnalyticsKvPrefix}${metricId}:${platform}:${current.start}:${current.end}`

const warn = (message: string, err: unknown) =>
  console.warn({ message, error: err instanceof Error ? err.message : String(err) })

/** The metric kept in KV, or null. A failed or unreadable read is a miss. */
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
 * `AdminApi` entrypoint only (docs/admin.md, "Analytics"). One metric of the dashboard's Analytics
 * pages, computed from the usage counts in D1 `pocketvcr-analytics` and kept in KV for
 * [MetricTtlSeconds], so opening a page does not scan the events again. 400 for a metric, range or
 * platform that is not one.
 *
 * Erasing an analytics ID's rows and the 25-month prune both delete events, so a past day's number
 * can fall after the fact, and a cached metric is behind until it expires.
 */
export const adminAnalyticsRoutes = new Hono<AdminEnv>().get('/:metricId', async (c) => {
  const { metricId } = parseOr400(AdminAnalyticsParam, c.req.param())
  const asked = query(c, AdminAnalyticsQuery)
  const now = Date.now()
  const window = windowOf(asked.range, asked.platform, now)
  const key = metricKey(metricId, window)
  if (!asked.refresh) {
    const hit = await cached(c.env.CONFIG, key)
    if (hit !== null && 'cached' in hit) return c.json({ ...hit, cached: true })
  }
  const credentials = AnalyticsMetrics[metricId].source === 'revenuecat' ? credentialsOf(c.env) : null
  let body: AdminAnalyticsMetric
  try {
    const payload = await Metrics[metricId]({
      db: c.env.ANALYTICS,
      window,
      revenuecat: credentials === null ? null : new RcChartsReader(credentials),
    })
    body = AdminAnalyticsMetric.parse({ ...payload, metricId, generatedAt: now, cached: false, window: window.current })
  } catch (error) {
    if (!(error instanceof MetricUnavailable)) throw error
    // Never cached: the next view asks RevenueCat again.
    return c.json({ kind: error.kind, metricId, reason: error.reason } satisfies AdminAnalyticsMetric)
  }
  c.executionCtx.waitUntil(
    c.env.CONFIG.put(key, JSON.stringify(body), { expirationTtl: MetricTtlSeconds }).catch((err: unknown) =>
      warn('analytics cache write failed', err),
    ),
  )
  return c.json(body)
})
