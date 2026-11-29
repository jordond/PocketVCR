import { WorkerEntrypoint } from 'cloudflare:workers'
import { Hono } from 'hono'
import type { AppEnv } from './env'
import { adminAnalyticsRoutes } from './features/analytics/admin-analytics.routes'
import { adminAuditRoutes } from './features/audit/admin-audit.routes'
import { adminConfigRoutes } from './features/config/admin-config.routes'
import { configRoutes } from './features/config/remote-config.routes'
import { EventsRepo } from './features/events/events.repo'
import { EventsPath, eventsRoutes, stampEvents } from './features/events/events.routes'
import { experimentResultsRoutes } from './features/results/experiment-results.routes'
import { notFound, onError } from './middleware/error-handler'
import { limitByIp, limitEvents } from './middleware/rate-limit'
import { requireAdmin } from './middleware/require-admin'

/**
 * The PocketVCR api: a health check, the store display config (`GET /v1/config`) and the usage
 * counts (`POST /v1/events`), behind the error shape and the rate limit. This is the Worker's
 * default handler, which `api.pocketvcr.com` reaches. It has no admin routes: `/v1/admin` and
 * everything under it gets the ordinary 404, whatever the request carries. The tests call it
 * with `app.request(...)`.
 */
const app = new Hono<AppEnv>()

app.onError(onError)
app.notFound(notFound)

// Runs first, so every answer of the path carries the header, including the rate limit's and
// the error handler's.
app.use(EventsPath, stampEvents)
// Charges the usage counts to their own allowance and everything else to the shared one.
app.use('*', (c, next) => (c.req.path === EventsPath ? limitEvents(c, next) : limitByIp(c, next)))

app.get('/health', (c) => c.json({ ok: true }))
app.route('/v1/config', configRoutes)
app.route(EventsPath, eventsRoutes)
app.all('/v1/admin', notFound)
app.all('/v1/admin/*', notFound)

/**
 * Serves the dashboard's routes, `/v1/admin/*`. Only `AdminApi` serves it, and only the
 * dashboard's Worker reaches `AdminApi`, over its service binding. `requireAdmin` stays in front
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
adminApp.route('/v1/admin/analytics', adminAnalyticsRoutes)

/**
 * Named entrypoint of the api for the dashboard. No route on the internet reaches it. Only a
 * service binding that names it (`"entrypoint": "AdminApi"` in admin/wrangler.jsonc) does.
 */
export class AdminApi extends WorkerEntrypoint<Cloudflare.Env> {
  override fetch(request: Request): Response | Promise<Response> {
    return adminApp.fetch(request, this.env, this.ctx)
  }
}

/**
 * Runs once a day (`triggers.crons` in wrangler.jsonc) and prunes the usage counts
 * older than 25 months.
 */
async function scheduled(_controller: ScheduledController, env: Cloudflare.Env): Promise<void> {
  const pruned = await new EventsRepo(env.ANALYTICS).prune(Date.now())
  console.log({ message: 'usage counts pruned', pruned })
}

export { app }

export default { fetch: app.fetch, scheduled } satisfies ExportedHandler<Cloudflare.Env>
