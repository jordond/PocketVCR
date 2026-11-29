/**
 * Hono environment for the api. The bindings, `Cloudflare.Env`, come from wrangler.jsonc through
 * `wrangler types` (worker-configuration.d.ts).
 */
export type AppEnv = { Bindings: Cloudflare.Env }

/**
 * Environment for a request `requireAdmin` admitted. `actor` comes from `X-Admin-Actor` and is kept
 * for the record only.
 */
export type AdminEnv = { Bindings: Cloudflare.Env; Variables: { actor: string } }
