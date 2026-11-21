/** The bindings come from wrangler.jsonc through `wrangler types` (worker-configuration.d.ts). */
export type Bindings = Cloudflare.Env

export type AppEnv = { Bindings: Bindings }
