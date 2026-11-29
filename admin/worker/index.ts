import { Hono } from 'hono'
import { secureHeaders } from 'hono/secure-headers'
import type { AdminWorkerEnv } from './env'
import { onError } from './errors'
import { cfAccess } from './middleware/cf-access'
import { sameOrigin } from './middleware/same-origin'
import { proxyRoutes } from './routes/proxy'

/**
 * The content security policy of the Worker's answers. The SPA's files carry the same one, and the
 * same other security headers, from public/_headers, since the assets are served without running the
 * Worker. headers.test.ts holds the two to each other. Everything is this origin's own: the scripts,
 * the styles and the fonts are bundled, and the page calls only `/api/*`.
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
 * The dashboard's Worker (docs/admin.md). `/api/*` is gated by Cloudflare Access and, for a change,
 * by its origin. It is answered here or proxied to the api. Any other path that reaches the Worker
 * is a file of the SPA. The tests build it with a key set of their own (`makeApp`).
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
    // A copy, so the headers above can be set on it.
    return new Response(response.body, response)
  })
  return app
}

export default makeApp()
