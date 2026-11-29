/**
 * The dashboard Worker's bindings, from wrangler.jsonc through `wrangler types`
 * (worker-configuration.d.ts), and its secret from bindings.d.ts: the api over the `API` service
 * binding, which `/api/*` is proxied to with the internal secret stamped on, and the SPA's files in
 * `ASSETS` for every other path.
 */
export type Bindings = Cloudflare.Env

export type Variables = { actor: string }

export type AdminWorkerEnv = { Bindings: Bindings; Variables: Variables }
