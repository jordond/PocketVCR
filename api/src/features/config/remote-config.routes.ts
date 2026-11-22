import { factsFromHeaders, RequestHeader, servedRemoteConfig } from '@pocketvcr/shared'
import { Hono } from 'hono'
import type { AppEnv } from '../../env'
import { revalidatedJson } from '../../http-cache'
import { D1RemoteConfigHistoryRepo } from './remote-config.history.repo'
import { KvRemoteConfigRepo } from './remote-config.kv'
import { RemoteConfigService } from './remote-config.service'

/** The response header with the history version KV holds. Absent while nothing is published. */
export const ConfigVersionHeader = 'X-PVCR-Config-Version'

/**
 * Every fact header, since the body depends on them: the resolver reads them for the conditions and
 * the experiments. The revalidate policy already keeps a shared cache from reusing one install's
 * answer for another; this says so to one that ignores it.
 */
const VaryBy = Object.values(RequestHeader).join(', ')

export const serviceOf = (env: Cloudflare.Env): RemoteConfigService =>
  new RemoteConfigService(new KvRemoteConfigRepo(env.CONFIG), new D1RemoteConfigHistoryRepo(env.DB))

/**
 * `GET /v1/config`: the store display config for this request (docs/api.md, "Serving"). The stored
 * document from KV, the default when there is none or it cannot be read, resolved for the request's
 * facts at the time of the request and stripped to the served shape. The body is the document
 * itself, in the shape of `contract/remote-config/`; when it was published goes in `Last-Modified`.
 * A condition can depend on the time or the install, so one document can serve different bodies, each
 * with the ETag of its own body.
 */
export const configRoutes = new Hono<AppEnv>().get('/', async (c) => {
  const { config, metadata } = await serviceOf(c.env).read()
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
