import type { AnalyticsMetricId } from '@pocketvcr/shared'
import { engagementMetrics } from './engagement'
import { featuresMetrics } from './features'
import { funnelsMetrics } from './funnels'
import type { Metric } from './metric'
import { overviewMetrics } from './overview'
import { platformMetrics } from './platform'
import { retentionMetrics } from './retention'
import { revenueMetrics } from './revenue'
import { usersMetrics } from './users'

export { type MetricContext, type MetricPayload, MetricUnavailable } from './metric'

export const MetricQueries: Record<AnalyticsMetricId, Metric> = {
  ...overviewMetrics,
  ...usersMetrics,
  ...engagementMetrics,
  ...retentionMetrics,
  ...funnelsMetrics,
  ...revenueMetrics,
  ...featuresMetrics,
  ...platformMetrics,
}
