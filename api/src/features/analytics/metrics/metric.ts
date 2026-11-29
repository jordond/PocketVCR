import type {
  AnalyticsBreakdownBody,
  AnalyticsCohortBody,
  AnalyticsFunnelBody,
  AnalyticsTableBody,
  AnalyticsTilesBody,
  AnalyticsTimeseriesBody,
} from '@pocketvcr/shared'
import type { RcChartsReader } from '../../../lib/revenuecat-charts'
import type { MetricWindow } from '../analytics.window'

/**
 * Every metric of the dashboard's Analytics pages, computed from D1 `pocketvcr-analytics`
 * (docs/admin.md, "Analytics"). Each is one or a few statements over `event`, and none reads a row a
 * debug build sent. A device is an analytics ID.
 */
type Stamped = 'metricId' | 'generatedAt' | 'cached' | 'window'
export type Tiles = Omit<AnalyticsTilesBody, Stamped>
type Timeseries = Omit<AnalyticsTimeseriesBody, Stamped>
export type Breakdown = Omit<AnalyticsBreakdownBody, Stamped>
export type Funnel = Omit<AnalyticsFunnelBody, Stamped>
export type Cohort = Omit<AnalyticsCohortBody, Stamped>
type Table = Omit<AnalyticsTableBody, Stamped>
export type MetricPayload = Tiles | Timeseries | Breakdown | Funnel | Cohort | Table

/**
 * A metric RevenueCat could not answer: no key, or a failed read.
 */
export class MetricUnavailable extends Error {
  constructor(
    readonly kind: 'not_connected' | 'unavailable',
    readonly reason?: string,
  ) {
    super(reason ?? kind)
  }
}

export type MetricContext = { db: D1Database; window: MetricWindow; revenuecat: RcChartsReader | null }
export type Metric = (context: MetricContext) => Promise<MetricPayload>
