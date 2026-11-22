/**
 * The dashboard's Worker. Its bindings come from wrangler.jsonc through `wrangler types`
 * (worker-configuration.d.ts), and its secret from bindings.d.ts.
 *
 * - `/api/*`: behind `cfAccess`, answered by the Worker (`/api/me`) or proxied to the api's
 *   `/v1/admin/*` over the `API` service binding with the internal secret stamped on.
 * - Everything else: the SPA's files, from `ASSETS`.
 */
export type Bindings = Cloudflare.Env

/** What a request that passed `cfAccess` carries: who is signed in. */
export type Variables = { actor: string }

export type AdminWorkerEnv = { Bindings: Bindings; Variables: Variables }
