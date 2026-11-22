import { AdminExperimentKeyParam, AdminExperimentResultsQuery } from '@pocketvcr/shared'
import { Hono } from 'hono'
import type { AdminEnv } from '../../env'
import { RcChartsReader, type RcCredentials } from '../../lib/revenuecat-charts'
import { parseOr400, query } from '../../validate'
import { D1RemoteConfigHistoryRepo } from '../config/remote-config.history.repo'
import { ResultsCache } from './experiment-results.cache'
import { ExperimentResultsService } from './experiment-results.service'

const set = (value: string | undefined): value is string => value !== undefined && value.trim() !== ''

/** The RevenueCat key and project, or null when either is unset or blank: `not_connected`. */
export const credentialsOf = (env: Cloudflare.Env): RcCredentials | null =>
  set(env.REVENUECAT_API_KEY) && set(env.REVENUECAT_PROJECT_ID)
    ? { apiKey: env.REVENUECAT_API_KEY.trim(), projectId: env.REVENUECAT_PROJECT_ID.trim() }
    : null

export const resultsServiceOf = (env: Cloudflare.Env): ExperimentResultsService => {
  const credentials = credentialsOf(env)
  return new ExperimentResultsService(
    new D1RemoteConfigHistoryRepo(env.DB),
    new ResultsCache(env.CONFIG),
    credentials === null ? null : new RcChartsReader(credentials),
  )
}

/**
 * `/v1/admin/experiments`, behind `requireAdmin` on the `AdminApi` entrypoint only (docs/api.md,
 * "Results"). The wire shape is `AdminExperimentResults` in `packages/shared/src/admin-results.ts`.
 *
 * - `GET /:key/results?from=&to=&refresh=`: purchases, revenue and new customers per arm of an
 *   experiment ever published, read from RevenueCat and cached. 404 for a key never published, 400
 *   for a bad key, day or `from` after `to`. Every RevenueCat outcome is a 200 with its `state`.
 */
export const experimentResultsRoutes = new Hono<AdminEnv>().get('/:key/results', async (c) => {
  const { key } = parseOr400(AdminExperimentKeyParam, c.req.param())
  const asked = query(c, AdminExperimentResultsQuery)
  return c.json(await resultsServiceOf(c.env).results(key, asked))
})
