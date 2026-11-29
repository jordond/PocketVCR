import {
  AdminAnalyticsMetric,
  AdminAuditList,
  AdminConfigHistory,
  AdminConfigVersionDocument,
  AdminErrorBody,
  AdminExperimentResults,
  AdminMe,
  type AdminProblem,
  AdminPublished,
  type AdminPublishBody,
  type AdminRollbackBody,
  AdminStoredConfig,
  type AnalyticsMetricId,
  type AnalyticsPlatform,
  type AnalyticsRange,
  ErrorCode,
} from '@pocketvcr/shared'
import type { z } from 'zod'

/**
 * The dashboard's calls, to its own Worker's `/api/*`, which proxies them to the api's
 * `/v1/admin/*` (docs/admin.md). Every answer is read against its shape from `@pocketvcr/shared`,
 * so a caller gets a typed value or an `ApiError` whose message can be shown as it is.
 */
const Base = '/api'

/**
 * A call that failed. `code` is the api's error code, or one of this client's own. `problems` are the
 * publish check's, one by one, when the api sent them with a refused publish, or empty otherwise.
 */
export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly code: string,
    message: string,
    readonly problems: readonly AdminProblem[] = [],
  ) {
    super(message)
    this.name = 'ApiError'
  }
}

/**
 * The codes this client gives when the api gave none.
 */
export const ClientErrorCode = {
  /**
   * The request did not get an answer, which is also what an Access sign-in redirect looks like.
   */
  Network: 'NETWORK',
  /**
   * An error status with a body not in the api's shape.
   */
  Http: 'HTTP_ERROR',
  /**
   * A success whose body is not in the shape expected.
   */
  Unexpected: 'UNEXPECTED_RESPONSE',
} as const

async function request<T>(path: string, schema: z.ZodType<T>, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers)
  if (init.body != null && !headers.has('content-type')) headers.set('content-type', 'application/json')
  let response: Response
  try {
    response = await fetch(`${Base}${path}`, { credentials: 'same-origin', ...init, headers })
  } catch {
    throw new ApiError(
      0,
      ClientErrorCode.Network,
      'The dashboard could not reach its server. If your session has ended, reload the page to sign in again.',
    )
  }
  const body: unknown = await response.json().catch(() => undefined)
  if (!response.ok) {
    const error = AdminErrorBody.safeParse(body)
    if (error.success) {
      const { code, message, problems } = error.data.error
      throw new ApiError(response.status, code, message, problems)
    }
    throw new ApiError(response.status, ClientErrorCode.Http, `The request failed with status ${response.status}.`)
  }
  const parsed = schema.safeParse(body)
  if (!parsed.success) {
    throw new ApiError(
      response.status,
      ClientErrorCode.Unexpected,
      'The answer was not in the shape the dashboard reads.',
    )
  }
  return parsed.data
}

/**
 * Who is signed in, answered by the dashboard's Worker from the Access session.
 */
export const getMe = () => request('/me', AdminMe)

/**
 * The stored store display config: D1's newest version, with when, who and why.
 */
export const getStoredConfig = () => request('/config', AdminStoredConfig)

/**
 * One page of the history, newest first: `limit` versions, older than `before` when given.
 */
export const getHistory = (limit: number, before?: number) =>
  request(`/config/history?${page(limit, before)}`, AdminConfigHistory)

export const getVersion = (version: number) => request(`/config/versions/${version}`, AdminConfigVersionDocument)

/**
 * One page of the audit log, newest first: `limit` rows, older than the id `before` when given.
 */
export const getAudit = (limit: number, before?: number) => request(`/audit?${page(limit, before)}`, AdminAuditList)

/**
 * Publishes a change: a partial document merged over the newest version, made against `baseVersion`.
 */
export const publishConfig = (body: AdminPublishBody) =>
  request('/config', AdminPublished, { method: 'PUT', body: JSON.stringify(body) })

export const rollbackConfig = (body: AdminRollbackBody) =>
  request('/config/rollback', AdminPublished, { method: 'POST', body: JSON.stringify(body) })

/**
 * One experiment's purchases per arm, read from RevenueCat by the api and cached there. With
 * `refresh`, the api reads RevenueCat again, at most once a minute for each experiment.
 */
export const getExperimentResults = (key: string, refresh = false) =>
  request(`/experiments/${encodeURIComponent(key)}/results${refresh ? '?refresh=1' : ''}`, AdminExperimentResults)

/**
 * One metric of the Analytics pages, computed by the api from the usage counts and cached there for
 * a quarter of an hour. With `refresh`, the api computes it again.
 */
export const getAnalyticsMetric = (
  metricId: AnalyticsMetricId,
  range: AnalyticsRange,
  platform: AnalyticsPlatform,
  refresh = false,
) =>
  request(
    `/analytics/${metricId}?${new URLSearchParams({ range, platform, ...(refresh ? { refresh: 'true' } : {}) }).toString()}`,
    AdminAnalyticsMetric,
  )

function page(limit: number, before: number | undefined): string {
  const query = new URLSearchParams({ limit: String(limit) })
  if (before !== undefined) query.set('before', String(before))
  return query.toString()
}

/**
 * The codes of the api's own errors, which the editor answers in its own way for some. They are the
 * shared `ErrorCode`, so a code the api renames fails to compile here.
 */
export const ApiErrorCode = ErrorCode
