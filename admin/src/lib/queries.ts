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
 * The stored document. Every query a publish changes is keyed under `['config']`, so a publish
 * refreshes them all by that prefix. The rest are keyed apart.
 */
export const StoredConfigQuery = { queryKey: ['config', 'stored'], queryFn: getStoredConfig } as const

/**
 * Who is signed in, as Cloudflare Access says. Not under `['config']`: a publish changes no one.
 */
export const MeQuery = { queryKey: ['me'], queryFn: getMe } as const

export const PageSize = 20

/**
 * Where the page after one whose rows have the ids (or versions) `ids`, newest first, starts: below
 * its oldest row, or nowhere when it was not full or reached the first. A refetch reads the pages
 * again in order and pages each from the one before it as it reads now, so a publish that moves the
 * first page along leaves no gap between pages.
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
 * A version's document never changes once written, so it is read once.
 */
export const versionQuery = (version: number) =>
  ({ queryKey: ['config', 'version', version], queryFn: () => getVersion(version), staleTime: Infinity }) as const

/**
 * An experiment's results per arm. Not under `['config']`: a publish changes nothing RevenueCat counted.
 */
export const resultsQuery = (key: string) =>
  ({ queryKey: ['results', key], queryFn: () => getExperimentResults(key), staleTime: 60_000 }) as const

/**
 * One analytics metric over a range on a platform. Not under `['config']`: a publish changes no count.
 */
export const analyticsQuery = (metricId: AnalyticsMetricId, range: AnalyticsRange, platform: AnalyticsPlatform) =>
  ({
    queryKey: ['analytics', metricId, range, platform],
    queryFn: () => getAnalyticsMetric(metricId, range, platform),
    staleTime: 5 * 60_000,
  }) as const
