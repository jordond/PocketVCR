import { factsFromHeaders, RequestHeader, servedRemoteConfig } from '@pocketvcr/shared'
import { Hono } from 'hono'
import type { AppEnv } from '../../env'
import { revalidatedJson } from '../../http-cache'
import { RemoteConfigService } from './remote-config.service'

/**
 * Response header that carries the history version KV holds. Absent while nothing is published.
 */
export const ConfigVersionHeader = 'X-PVCR-Config-Version'

/**
 * Lists every fact header in `Vary`, since the body depends on them: the resolver reads them for
 * the conditions and the experiments. The revalidate policy already keeps a shared cache from
 * reusing one install's answer for another. `Vary` covers a cache that ignores the policy.
 */
const VaryBy = Object.values(RequestHeader).join(', ')

/**
 * `GET /v1/config`: returns the store display config for this request. Reads the stored document
 * from KV (the default when there is none or it cannot be read), resolves it for the request's
 * facts at the time of the request, and strips it to the served shape. The body is the document
 * itself, in the shape of `contract/remote-config/`. `Last-Modified` carries the publish time. A
 * condition can depend on the time or the install, so one document can serve different bodies, each
 * with the ETag of its own body.
 */
export const configRoutes = new Hono<AppEnv>().get('/', async (c) => {
  const { config, metadata } = await RemoteConfigService.from(c.env).read()
  const served = servedRemoteConfig(
    config,
    factsFromHeaders((name) => c.req.header(name)),
    Date.now(),
  )
  c.header('Vary', VaryBy)
  if (metadata !== null) {
    c.header('Last-Modified', new Date(metadata.publishedAt).toUTCString())
    c.header(ConfigVersionHeader, String(metadata.version))
  }
  return revalidatedJson(c, served)
})
