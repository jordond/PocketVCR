import {
  type AdminConfigHistory,
  AdminListQuery,
  AdminPublishBody,
  type AdminPublished,
  AdminRollbackBody,
  AdminVersionParam,
} from '@pocketvcr/shared'
import { Hono } from 'hono'
import type { AdminEnv } from '../../env'
import { jsonBody, parseOr400, query } from '../../validate'
import { type Published, RemoteConfigService } from './remote-config.service'

const published = ({ version, publishedAt, config, warnings }: Published): AdminPublished => ({
  version,
  publishedAt,
  config,
  warnings,
})

/**
 * `/v1/admin/config`, behind `requireAdmin`. Serves the dashboard's reads and writes of the store
 * display config through `RemoteConfigService`. The wire shapes are in
 * `packages/shared/src/admin.ts`, outside the contract. No CORS headers: the only caller is the
 * dashboard's Worker, over a service binding.
 *
 * - `GET /`: returns the stored document (D1's newest row) with its version, time, actor and note,
 *   plus the version KV serves.
 * - `GET /history?limit=&before=`: lists the newest versions, newest first. With `before`, lists
 *   those older than it.
 * - `GET /versions/:version`: returns one version with its document as written, for a diff.
 *   404 when there is none.
 * - `PUT /` `{ config, note?, baseVersion? }`: publishes the config, merged over the newest and
 *   checked whole. A document that fails the check gets a 400 naming every problem with its path.
 * - `POST /rollback` `{ version, note?, baseVersion? }`: publishes that version again.
 *
 * With `baseVersion`, a write made against a version that is no longer the newest gets a 409.
 */
export const adminConfigRoutes = new Hono<AdminEnv>()
  .get('/', async (c) => c.json(await RemoteConfigService.from(c.env).stored()))
  .get('/history', async (c) => {
    const { limit, before } = query(c, AdminListQuery)
    const versions = await RemoteConfigService.from(c.env).versions(limit, before)
    const body: AdminConfigHistory = {
      versions: versions.map(({ version, createdAt, actor, note }) => ({
        version,
        publishedAt: createdAt,
        actor,
        note,
      })),
    }
    return c.json(body)
  })
  .get('/versions/:version', async (c) => {
    const { version } = parseOr400(AdminVersionParam, c.req.param())
    return c.json(await RemoteConfigService.from(c.env).version(version))
  })
  .put('/', async (c) => {
    const { config, note, baseVersion } = await jsonBody(c, AdminPublishBody)
    const author = { actor: c.var.actor, note: note ?? null }
    return c.json(published(await RemoteConfigService.from(c.env).publish(config, author, baseVersion)))
  })
  .post('/rollback', async (c) => {
    const { version, note, baseVersion } = await jsonBody(c, AdminRollbackBody)
    const author = { actor: c.var.actor, note: note ?? null }
    return c.json(published(await RemoteConfigService.from(c.env).rollback(version, author, baseVersion)))
  })
