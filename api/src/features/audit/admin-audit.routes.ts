import { type AdminAuditList, AdminListQuery } from '@pocketvcr/shared'
import { Hono } from 'hono'
import type { AdminEnv } from '../../env'
import { query } from '../../validate'
import { AdminAuditRepo } from './admin-audit.repo'

/** `GET /v1/admin/audit?limit=`: the newest rows of the audit log, newest first, behind `requireAdmin`. */
export const adminAuditRoutes = new Hono<AdminEnv>().get('/', async (c) => {
  const { limit } = query(c, AdminListQuery)
  const body: AdminAuditList = { entries: await new AdminAuditRepo(c.env.DB).list(limit) }
  return c.json(body)
})
