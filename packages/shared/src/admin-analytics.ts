import { z } from 'zod'

/*
 * Defines the wire shapes for `/v1/admin/analytics/:metricId`. Only the dashboard calls it, and
 * like the rest of `/v1/admin/*` these shapes are outside the contract.
 *
 * Each metric is one card on one page. Its id names the card and the page, and its `kind` selects
 * the response body. The dashboard draws each kind one way. The api computes metrics from the usage
 * counts in D1 `pocketvcr-analytics`, and the three revenue tiles from RevenueCat's charts.
 */

export const AnalyticsPages = [
  'overview',
  'users',
  'engagement',
  'retention',
  'funnels',
  'revenue',
  'features',
  'platform',
] as const
export type AnalyticsPage = (typeof AnalyticsPages)[number]

export const AnalyticsKinds = ['tiles', 'timeseries', 'breakdown', 'funnel', 'cohort', 'table'] as const
export type AnalyticsKind = (typeof AnalyticsKinds)[number]

type MetricMeta = { readonly page: AnalyticsPage; readonly kind: AnalyticsKind; readonly source: 'd1' | 'revenuecat' }

/**
 * Lists every metric in the order its page shows them.
 */
export const AnalyticsMetrics = {
  'overview.tiles': { page: 'overview', kind: 'tiles', source: 'd1' },
  'overview.activeDevices': { page: 'overview', kind: 'timeseries', source: 'd1' },
  'overview.activation': { page: 'overview', kind: 'funnel', source: 'd1' },
  'overview.platforms': { page: 'overview', kind: 'breakdown', source: 'd1' },

  'users.tiles': { page: 'users', kind: 'tiles', source: 'd1' },
  'users.newDevices': { page: 'users', kind: 'timeseries', source: 'd1' },
  'users.standing': { page: 'users', kind: 'breakdown', source: 'd1' },
  'users.forms': { page: 'users', kind: 'breakdown', source: 'd1' },
  'users.languages': { page: 'users', kind: 'breakdown', source: 'd1' },

  'engagement.tiles': { page: 'engagement', kind: 'tiles', source: 'd1' },
  'engagement.daysActive': { page: 'engagement', kind: 'breakdown', source: 'd1' },
  'engagement.topScreens': { page: 'engagement', kind: 'breakdown', source: 'd1' },
  'engagement.lastScreens': { page: 'engagement', kind: 'breakdown', source: 'd1' },
  'engagement.deck': { page: 'engagement', kind: 'tiles', source: 'd1' },
  'engagement.watched': { page: 'engagement', kind: 'breakdown', source: 'd1' },

  'retention.days': { page: 'retention', kind: 'tiles', source: 'd1' },
  'retention.weekly': { page: 'retention', kind: 'cohort', source: 'd1' },

  'funnels.activation': { page: 'funnels', kind: 'funnel', source: 'd1' },
  'funnels.export': { page: 'funnels', kind: 'funnel', source: 'd1' },
  'funnels.exportOutcomes': { page: 'funnels', kind: 'breakdown', source: 'd1' },
  'funnels.exportErrors': { page: 'funnels', kind: 'breakdown', source: 'd1' },
  'funnels.store': { page: 'funnels', kind: 'funnel', source: 'd1' },
  'funnels.doors': { page: 'funnels', kind: 'breakdown', source: 'd1' },
  'funnels.gates': { page: 'funnels', kind: 'table', source: 'd1' },
  'funnels.promos': { page: 'funnels', kind: 'table', source: 'd1' },

  'revenue.totals': { page: 'revenue', kind: 'tiles', source: 'revenuecat' },
  'revenue.items': { page: 'revenue', kind: 'breakdown', source: 'd1' },
  'revenue.purchaseOutcomes': { page: 'revenue', kind: 'breakdown', source: 'd1' },
  'revenue.purchaseFailures': { page: 'revenue', kind: 'breakdown', source: 'd1' },
  'revenue.restores': { page: 'revenue', kind: 'breakdown', source: 'd1' },
  'revenue.experiments': { page: 'revenue', kind: 'table', source: 'd1' },

  'features.look': { page: 'features', kind: 'breakdown', source: 'd1' },
  'features.label': { page: 'features', kind: 'breakdown', source: 'd1' },
  'features.exportQuality': { page: 'features', kind: 'breakdown', source: 'd1' },
  'features.exportFormat': { page: 'features', kind: 'breakdown', source: 'd1' },
  'features.exportOptions': { page: 'features', kind: 'breakdown', source: 'd1' },
  'features.edits': { page: 'features', kind: 'breakdown', source: 'd1' },
  'features.settings': { page: 'features', kind: 'breakdown', source: 'd1' },
  'features.deckStyles': { page: 'features', kind: 'breakdown', source: 'd1' },
  'features.soundSets': { page: 'features', kind: 'breakdown', source: 'd1' },
  'features.appIcons': { page: 'features', kind: 'breakdown', source: 'd1' },

  'platform.versions': { page: 'platform', kind: 'breakdown', source: 'd1' },
  'platform.os': { page: 'platform', kind: 'breakdown', source: 'd1' },
  'platform.failures': { page: 'platform', kind: 'timeseries', source: 'd1' },
  'platform.devices': { page: 'platform', kind: 'table', source: 'd1' },
} as const satisfies Record<string, MetricMeta>

export type AnalyticsMetricId = keyof typeof AnalyticsMetrics
export const AnalyticsMetricIds = Object.keys(AnalyticsMetrics) as [AnalyticsMetricId, ...AnalyticsMetricId[]]

export const AnalyticsRanges = ['7d', '30d', '90d'] as const
export type AnalyticsRange = (typeof AnalyticsRanges)[number]
export const AnalyticsRangeDays: Record<AnalyticsRange, number> = { '7d': 7, '30d': 30, '90d': 90 }

export const AnalyticsPlatforms = ['all', 'android', 'ios'] as const
export type AnalyticsPlatform = (typeof AnalyticsPlatforms)[number]

export const AdminAnalyticsParam = z.strictObject({ metricId: z.enum(AnalyticsMetricIds) })

/**
 * Query: `?range=&platform=&refresh=`. Days are UTC. `refresh=true` recomputes the metric instead
 * of answering from the cache.
 */
export const AdminAnalyticsQuery = z.strictObject({
  range: z.enum(AnalyticsRanges).default('30d'),
  platform: z.enum(AnalyticsPlatforms).default('all'),
  refresh: z.stringbool().default(false),
})
export type AdminAnalyticsQuery = z.infer<typeof AdminAnalyticsQuery>

/**
 * `percent` is a fraction, 0.25 for 25%. `usd` is US dollars.
 */
export const AnalyticsUnits = ['count', 'percent', 'ratio', 'usd'] as const
const Unit = z.enum(AnalyticsUnits)
export type AnalyticsUnit = z.infer<typeof Unit>

const base = {
  metricId: z.enum(AnalyticsMetricIds),
  /**
   * Computation time, in epoch milliseconds.
   */
  generatedAt: z.number(),
  cached: z.boolean(),
  /**
   * Window bounds in epoch milliseconds, `end` exclusive. Covers whole UTC days, except
   * today, which is partial.
   */
  window: z.object({ start: z.number(), end: z.number() }),
}

/**
 * Pairs a number with the same number from the previous window, when there is a previous window.
 */
export const AnalyticsTile = z.object({
  key: z.string(),
  unit: Unit,
  value: z.number().nullable(),
  previous: z.number().nullable(),
})
export type AnalyticsTile = z.infer<typeof AnalyticsTile>

export const AnalyticsTilesBody = z.object({ kind: z.literal('tiles'), ...base, tiles: z.array(AnalyticsTile) })
export type AnalyticsTilesBody = z.infer<typeof AnalyticsTilesBody>

/**
 * Holds one value per bucket for each series. A bucket is a UTC day, `YYYY-MM-DD`.
 */
export const AnalyticsTimeseriesBody = z.object({
  kind: z.literal('timeseries'),
  ...base,
  buckets: z.array(z.string()),
  series: z.array(z.object({ key: z.string(), unit: Unit, values: z.array(z.number()) })),
})
export type AnalyticsTimeseriesBody = z.infer<typeof AnalyticsTimeseriesBody>

/**
 * Lists rows by key, largest first. Each row has one value per series.
 */
export const AnalyticsBreakdownBody = z.object({
  kind: z.literal('breakdown'),
  ...base,
  series: z.array(z.object({ key: z.string(), unit: Unit })),
  rows: z.array(z.object({ key: z.string(), values: z.record(z.string(), z.number()) })),
})
export type AnalyticsBreakdownBody = z.infer<typeof AnalyticsBreakdownBody>

/**
 * Lists steps in order. Each step counts the devices that reached it.
 */
export const AnalyticsFunnelBody = z.object({
  kind: z.literal('funnel'),
  ...base,
  steps: z.array(z.object({ key: z.string(), count: z.number() })),
})
export type AnalyticsFunnelBody = z.infer<typeof AnalyticsFunnelBody>

/**
 * Groups devices into cohorts by the week of their first open, oldest first. `returned[k]` counts
 * the cohort members active `k` weeks later. `returned[0]` is the first week itself, and null marks
 * a week that has not happened yet.
 */
export const AnalyticsCohortBody = z.object({
  kind: z.literal('cohort'),
  ...base,
  cohorts: z.array(z.object({ start: z.string(), size: z.number(), returned: z.array(z.number().nullable()) })),
})
export type AnalyticsCohortBody = z.infer<typeof AnalyticsCohortBody>

export const AnalyticsTableBody = z.object({
  kind: z.literal('table'),
  ...base,
  columns: z.array(z.object({ key: z.string(), unit: z.enum([...AnalyticsUnits, 'text']) })),
  rows: z.array(z.record(z.string(), z.union([z.string(), z.number(), z.null()]))),
})
export type AnalyticsTableBody = z.infer<typeof AnalyticsTableBody>

/**
 * Reports a RevenueCat metric that could not be read, with the reason: no key is set
 * (`not_connected`) or the read failed (`unavailable`). Never cached.
 */
export const AnalyticsUnavailableBody = z.object({
  kind: z.enum(['not_connected', 'unavailable']),
  metricId: z.enum(AnalyticsMetricIds),
  reason: z.string().optional(),
})
export type AnalyticsUnavailableBody = z.infer<typeof AnalyticsUnavailableBody>

export const AdminAnalyticsMetric = z.discriminatedUnion('kind', [
  AnalyticsTilesBody,
  AnalyticsTimeseriesBody,
  AnalyticsBreakdownBody,
  AnalyticsFunnelBody,
  AnalyticsCohortBody,
  AnalyticsTableBody,
  AnalyticsUnavailableBody,
])
export type AdminAnalyticsMetric = z.infer<typeof AdminAnalyticsMetric>

/**
 * KV prefix for cached metrics. Differs from `remote_config` and from the
 * results' `results:` prefix.
 */
export const AnalyticsKvPrefix = 'analytics:'
