// Before every test: empty every local binding, then apply api/migrations and
// api/migrations-analytics to the local D1 databases, so each test starts from databases with the tables and no rows, and an empty KV. vite.config.ts reads the
// migrations in Node and passes them in as TEST_MIGRATIONS.
//
// Round every test: no request may reach RevenueCat (src/test/outbound-guard.ts). One that tried
// fails its test once it ends.
import { applyD1Migrations, type D1Migration, reset } from 'cloudflare:test'
import { env } from 'cloudflare:workers'
import { afterEach, beforeEach } from 'vitest'
import { installOutboundGuard, takeBlockedCalls } from './outbound-guard'

const { TEST_MIGRATIONS, TEST_ANALYTICS_MIGRATIONS } = env as unknown as {
  TEST_MIGRATIONS: D1Migration[]
  TEST_ANALYTICS_MIGRATIONS: D1Migration[]
}

installOutboundGuard()

beforeEach(async () => {
  await reset()
  await applyD1Migrations(env.DB, TEST_MIGRATIONS)
  await applyD1Migrations(env.ANALYTICS, TEST_ANALYTICS_MIGRATIONS)
})

afterEach(() => {
  const blocked = takeBlockedCalls()
  if (blocked.length > 0) throw new Error(`a test tried to reach RevenueCat without a stub: ${blocked.join(', ')}`)
})
