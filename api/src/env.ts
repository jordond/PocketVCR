/**
 * The api's Hono environment. The bindings, `Cloudflare.Env`, come from wrangler.jsonc through
 * `wrangler types` (worker-configuration.d.ts).
 */
export type AppEnv = { Bindings: Cloudflare.Env }

/**
 * A request `requireAdmin` admitted: who made it, from `X-Admin-Actor`, kept for the record only.
 */
export type AdminEnv = { Bindings: Cloudflare.Env; Variables: { actor: string } }
