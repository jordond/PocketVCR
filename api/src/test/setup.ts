// Before every test: empty every local binding, then apply api/migrations to the local D1, so each
// test starts from a database with the tables and no rows, and an empty KV. vite.config.ts reads the
// migrations in Node and passes them in as TEST_MIGRATIONS.
import { applyD1Migrations, type D1Migration, reset } from 'cloudflare:test'
import { env } from 'cloudflare:workers'
import { beforeEach } from 'vitest'

const { TEST_MIGRATIONS } = env as unknown as { TEST_MIGRATIONS: D1Migration[] }

beforeEach(async () => {
  await reset()
  await applyD1Migrations(env.DB, TEST_MIGRATIONS)
})
