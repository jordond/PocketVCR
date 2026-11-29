import { Hono } from 'hono'
import { secureHeaders } from 'hono/secure-headers'
import type { AdminWorkerEnv } from './env'
import { onError } from './errors'
import { cfAccess } from './middleware/cf-access'
import { sameOrigin } from './middleware/same-origin'
import { proxyRoutes } from './routes/proxy'

/**
 * Content security policy of the Worker's answers. The SPA's files carry the same policy, and the
 * same other security headers, from public/_headers, since the assets are served without running
 * the Worker. headers.test.ts checks that the two match. Everything comes from this origin: the
 * scripts, the styles and the fonts are bundled, and the page calls only `/api/*`.
 */
export const ContentSecurityPolicy = {
  defaultSrc: ["'self'"],
  scriptSrc: ["'self'"],
  styleSrc: ["'self'"],
  fontSrc: ["'self'"],
  imgSrc: ["'self'", 'data:'],
  connectSrc: ["'self'"],
  objectSrc: ["'none'"],
  baseUri: ["'none'"],
  formAction: ["'self'"],
  frameAncestors: ["'none'"],
}

/**
 * Builds the dashboard's Worker. `/api/*` is gated by Cloudflare Access and, for a write, by its
 * origin. It is answered here or proxied to the api. Any other path that reaches the Worker is a
 * file of the SPA. The tests build it with their own key set (`makeApp`).
 */
export function makeApp(access = cfAccess()): Hono<AdminWorkerEnv> {
  const app = new Hono<AdminWorkerEnv>()
  app.onError(onError)
  app.use('*', secureHeaders({ contentSecurityPolicy: ContentSecurityPolicy, xFrameOptions: 'DENY' }))
  app.use('/api/*', access)
  app.use('/api/*', sameOrigin)
  app.route('/', proxyRoutes)
  app.all('*', async (c) => {
    const response = await c.env.ASSETS.fetch(c.req.raw)
    // Copies the response, so the headers above can be set on it.
    return new Response(response.body, response)
  })
  return app
}

export default makeApp()
