import type { AnalyticsMetricId, AnalyticsPlatform, AnalyticsRange } from '@pocketvcr/shared'
import { infiniteQueryOptions } from '@tanstack/react-query'
import {
  getAnalyticsMetric,
  getAudit,
  getExperimentResults,
  getHistory,
  getMe,
  getStoredConfig,
  getVersion,
} from './api'

/**
 * Reads the stored document. Every query a publish changes is keyed under `['config']`, so a
 * publish refreshes them all by that prefix. The rest are keyed apart.
 */
export const StoredConfigQuery = { queryKey: ['config', 'stored'], queryFn: getStoredConfig } as const

/**
 * Reads who is signed in, according to Cloudflare Access. Not under `['config']`: a
 * publish changes no one.
 */
export const MeQuery = { queryKey: ['me'], queryFn: getMe } as const

export const PageSize = 20

/**
 * Returns where the next page starts, given a page whose rows have the ids (or versions) `ids`,
 * newest first: below its oldest row, or undefined when the page was not full or reached the first
 * row. A refetch reads the pages again in order and starts each from the previous page as it reads
 * now, so a publish that shifts the first page leaves no gap between pages.
 */
export function olderThan(ids: readonly number[]): number | undefined {
  const oldest = ids.at(-1)
  return ids.length === PageSize && oldest !== undefined && oldest > 1 ? oldest : undefined
}

export const HistoryPagesQuery = infiniteQueryOptions({
  queryKey: ['config', 'history'],
  queryFn: ({ pageParam }) => getHistory(PageSize, pageParam),
  initialPageParam: undefined as number | undefined,
  getNextPageParam: (page) => olderThan(page.versions.map(({ version }) => version)),
})

export const AuditPagesQuery = infiniteQueryOptions({
  queryKey: ['config', 'audit'],
  queryFn: ({ pageParam }) => getAudit(PageSize, pageParam),
  initialPageParam: undefined as number | undefined,
  getNextPageParam: (page) => olderThan(page.entries.map(({ id }) => id)),
})

/**
 * Reads one version. Its document never changes once written, so it is read once.
 */
export const versionQuery = (version: number) =>
  ({ queryKey: ['config', 'version', version], queryFn: () => getVersion(version), staleTime: Infinity }) as const

/**
 * Reads an experiment's results per arm. Not under `['config']`: a publish changes
 * nothing RevenueCat counted.
 */
export const resultsQuery = (key: string) =>
  ({ queryKey: ['results', key], queryFn: () => getExperimentResults(key), staleTime: 60_000 }) as const

/**
 * Reads one analytics metric over a range on a platform. Not under `['config']`: a
 * publish changes no count.
 */
export const analyticsQuery = (metricId: AnalyticsMetricId, range: AnalyticsRange, platform: AnalyticsPlatform) =>
  ({
    queryKey: ['analytics', metricId, range, platform],
    queryFn: () => getAnalyticsMetric(metricId, range, platform),
    staleTime: 5 * 60_000,
  }) as const
