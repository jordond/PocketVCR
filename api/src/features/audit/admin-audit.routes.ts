import { type AdminAuditList, AdminListQuery } from '@pocketvcr/shared'
import { Hono } from 'hono'
import type { AdminEnv } from '../../env'
import { query } from '../../validate'
import { AdminAuditRepo } from './admin-audit.repo'

/**
 * `GET /v1/admin/audit?limit=&before=`, behind `requireAdmin`. Returns the newest rows of the audit
 * log, newest first. With `before`, returns the rows older than that id, for the next page.
 */
export const adminAuditRoutes = new Hono<AdminEnv>().get('/', async (c) => {
  const { limit, before } = query(c, AdminListQuery)
  const body: AdminAuditList = { entries: await new AdminAuditRepo(c.env.DB).list(limit, before) }
  return c.json(body)
})
