import { AdminExperimentKeyParam, AdminExperimentResultsQuery } from '@pocketvcr/shared'
import { Hono } from 'hono'
import type { AdminEnv } from '../../env'
import { parseOr400, query } from '../../validate'
import { ExperimentResultsService } from './experiment-results.service'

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
  return c.json(await ExperimentResultsService.from(c.env).results(key, asked))
})
