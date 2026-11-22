// Before every test: empty every local binding, then apply api/migrations to the local D1, so each
// test starts from a database with the tables and no rows, and an empty KV. vite.config.ts reads the
// migrations in Node and passes them in as TEST_MIGRATIONS.
//
// Round every test: no request may reach RevenueCat (src/test/outbound-guard.ts). One that tried
// fails its test once it ends.
import { applyD1Migrations, type D1Migration, reset } from 'cloudflare:test'
import { env } from 'cloudflare:workers'
import { afterEach, beforeEach } from 'vitest'
import { installOutboundGuard, takeBlockedCalls } from './outbound-guard'

const { TEST_MIGRATIONS } = env as unknown as { TEST_MIGRATIONS: D1Migration[] }

installOutboundGuard()

beforeEach(async () => {
  await reset()
  await applyD1Migrations(env.DB, TEST_MIGRATIONS)
})

afterEach(() => {
  const blocked = takeBlockedCalls()
  if (blocked.length > 0) throw new Error(`a test tried to reach RevenueCat without a stub: ${blocked.join(', ')}`)
})
