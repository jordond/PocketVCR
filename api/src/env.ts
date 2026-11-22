/** The bindings come from wrangler.jsonc through `wrangler types` (worker-configuration.d.ts). */
export type Bindings = Cloudflare.Env

export type AppEnv = { Bindings: Bindings }

/** A request `requireAdmin` admitted: who made it, from `X-Admin-Actor`, kept for the record only. */
export type AdminEnv = { Bindings: Bindings; Variables: { actor: string } }
