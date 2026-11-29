/**
 * Bindings of the dashboard Worker, from wrangler.jsonc through `wrangler types`
 * (worker-configuration.d.ts), plus its secret from bindings.d.ts. `API` is the service binding to
 * the api: `/api/*` is proxied to it with the internal secret added. `ASSETS` holds the SPA's files
 * for every other path.
 */
export type Bindings = Cloudflare.Env

export type Variables = { actor: string }

export type AdminWorkerEnv = { Bindings: Bindings; Variables: Variables }
