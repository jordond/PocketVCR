import { getAudit, getExperimentResults, getHistory, getStoredConfig, getVersion } from './api'

/** The queries of the dashboard, keyed so a publish can refresh all that it changed (`['config']`). */
export const StoredConfigQuery = { queryKey: ['config', 'stored'], queryFn: getStoredConfig } as const

/** How many versions or audit rows a page lists. */
export const PageSize = 20

export const historyQuery = (before?: number) =>
  ({ queryKey: ['config', 'history', before ?? null], queryFn: () => getHistory(PageSize, before) }) as const

/** A version's document never changes once written, so it is read once. */
export const versionQuery = (version: number) =>
  ({ queryKey: ['config', 'version', version], queryFn: () => getVersion(version), staleTime: Infinity }) as const

/** An experiment's results per arm. Not under `['config']`: a publish changes nothing RevenueCat counted. */
export const resultsQuery = (key: string) =>
  ({ queryKey: ['results', key], queryFn: () => getExperimentResults(key), staleTime: 60_000 }) as const

export const auditQuery = (before?: number) =>
  ({ queryKey: ['config', 'audit', before ?? null], queryFn: () => getAudit(PageSize, before) }) as const
