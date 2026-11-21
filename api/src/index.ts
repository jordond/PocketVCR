import { Hono } from 'hono'
import type { AppEnv } from './env'
import { configRoutes } from './features/config/remote-config.routes'
import { notFound, onError } from './middleware/error-handler'
import { limitByIp } from './middleware/rate-limit'

/**
 * The PocketVCR api: a health check and the store display config (`GET /v1/config`), behind the
 * error shape and the rate limit. The Hono app is the Worker itself, and the tests call it with
 * `app.request(...)`.
 */
const app = new Hono<AppEnv>()

app.onError(onError)
app.notFound(notFound)

app.use('*', limitByIp)

app.get('/health', (c) => c.json({ ok: true }))
app.route('/v1/config', configRoutes)

export default app
