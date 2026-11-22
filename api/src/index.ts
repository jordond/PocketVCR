import { WorkerEntrypoint } from 'cloudflare:workers'
import { Hono } from 'hono'
import type { AppEnv } from './env'
import { adminAuditRoutes } from './features/audit/admin-audit.routes'
import { adminConfigRoutes } from './features/config/admin-config.routes'
import { configRoutes } from './features/config/remote-config.routes'
import { experimentResultsRoutes } from './features/results/experiment-results.routes'
import { notFound, onError } from './middleware/error-handler'
import { limitByIp } from './middleware/rate-limit'
import { requireAdmin } from './middleware/require-admin'

/**
 * The PocketVCR api: a health check and the store display config (`GET /v1/config`), behind the
 * error shape and the rate limit. This is the Worker's default handler, what `api.pocketvcr.com`
 * reaches. It has no admin routes: `/v1/admin` and everything under it is its ordinary 404, whatever
 * the request carries. The tests call it with `app.request(...)`.
 */
const app = new Hono<AppEnv>()

app.onError(onError)
app.notFound(notFound)

app.use('*', limitByIp)

app.get('/health', (c) => c.json({ ok: true }))
app.route('/v1/config', configRoutes)
app.all('/v1/admin', notFound)
app.all('/v1/admin/*', notFound)

/**
 * The dashboard's routes, `/v1/admin/*` (docs/api.md, "Admin routes"). Served only by [AdminApi],
 * which only the dashboard's Worker reaches, over its service binding. `requireAdmin` stays in front
 * of every path as the second lock.
 */
export const adminApp = new Hono<AppEnv>()

adminApp.onError(onError)
adminApp.notFound(notFound)

adminApp.use('*', limitByIp)
adminApp.use('*', requireAdmin)
adminApp.route('/v1/admin/config', adminConfigRoutes)
adminApp.route('/v1/admin/audit', adminAuditRoutes)
adminApp.route('/v1/admin/experiments', experimentResultsRoutes)

/**
 * The api's named entrypoint for the dashboard. No route on the internet reaches it: only a service
 * binding that names it (`"entrypoint": "AdminApi"` in admin/wrangler.jsonc) does.
 */
export class AdminApi extends WorkerEntrypoint<Cloudflare.Env> {
  override fetch(request: Request): Response | Promise<Response> {
    return adminApp.fetch(request, this.env, this.ctx)
  }
}

export default app
