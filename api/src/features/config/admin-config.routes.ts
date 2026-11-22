import {
  type AdminConfigHistory,
  AdminListQuery,
  AdminPublishBody,
  type AdminPublished,
  AdminRollbackBody,
} from '@pocketvcr/shared'
import { Hono } from 'hono'
import type { AdminEnv } from '../../env'
import { jsonBody, query } from '../../validate'
import type { Published } from './remote-config.service'
import { serviceOf } from './remote-config.routes'

const published = ({ version, publishedAt, config }: Published): AdminPublished => ({ version, publishedAt, config })

/**
 * `/v1/admin/config`: the dashboard's reads and writes of the store display config (docs/api.md,
 * "Admin routes"), over [RemoteConfigService], behind `requireAdmin`. The wire shapes are in
 * `packages/shared/src/admin.ts`, outside the contract. No CORS headers: the only caller is the
 * dashboard's Worker, over a service binding.
 *
 * - `GET /`: the stored document, D1's newest row, with its version, time, actor and note, and the
 *   version KV serves beside it.
 * - `GET /history?limit=`: the newest versions, newest first.
 * - `PUT /` `{ config, note?, baseVersion? }`: publishes, merged over the newest and checked whole. A document that
 *   does not pass is a 400 naming every problem with its path.
 * - `POST /rollback` `{ version, note?, baseVersion? }`: publishes that version again.
 *
 * With `baseVersion`, a write made against a version that is no longer the newest is a 409.
 */
export const adminConfigRoutes = new Hono<AdminEnv>()
  .get('/', async (c) => c.json(await serviceOf(c.env).stored()))
  .get('/history', async (c) => {
    const { limit } = query(c, AdminListQuery)
    const versions = await serviceOf(c.env).versions(limit)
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
  .put('/', async (c) => {
    const { config, note, baseVersion } = await jsonBody(c, AdminPublishBody)
    const author = { actor: c.var.actor, note: note ?? null }
    return c.json(published(await serviceOf(c.env).publish(config, author, baseVersion)))
  })
  .post('/rollback', async (c) => {
    const { version, note, baseVersion } = await jsonBody(c, AdminRollbackBody)
    const author = { actor: c.var.actor, note: note ?? null }
    return c.json(published(await serviceOf(c.env).rollback(version, author, baseVersion)))
  })
