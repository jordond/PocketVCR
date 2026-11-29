import type { D1Migration } from 'cloudflare:test'
import { env } from 'cloudflare:workers'

/**
 * The bindings vite.config.ts adds for the tests alone: the migrations, the contract fixtures by
 * file name, and wrangler.jsonc as committed.
 */
type TestBindings = {
  TEST_MIGRATIONS: D1Migration[]
  TEST_ANALYTICS_MIGRATIONS: D1Migration[]
  TEST_FIXTURES: Record<string, string>
  TEST_STORED_FIXTURES: Record<string, string>
  TEST_ANALYTICS_FIXTURES: Record<string, string>
  TEST_WRANGLER: string
}

/**
 * The tests' bindings, `Cloudflare.Env` with the test-only ones typed. They are typed here, not
 * declared on `Cloudflare.Env`, so that the Worker's own code cannot read one and still compile.
 */
export const testEnv = env as Cloudflare.Env & TestBindings
