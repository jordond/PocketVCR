import { cloudflareTest, readD1Migrations } from '@cloudflare/vitest-plugin'
import { readdirSync, readFileSync } from 'node:fs'
import { join } from 'node:path'
import { fileURLToPath } from 'node:url'
import { defineConfig } from 'vite-plus'
import { experimental_readRawConfig } from 'wrangler'

// Vite+ lints, formats and tests the api, in the site's house style. Wrangler builds, runs and deploys
// the Worker itself and does not read this file.

/**
 * Reads each file of a contract/ directory by name, as text, for the contract tests (workerd
 * has no file system).
 */
const contractFixtures = (folder: string): Record<string, string> => {
  const directory = fileURLToPath(new URL(`../contract/${folder}/`, import.meta.url).href)
  return Object.fromEntries(
    readdirSync(directory)
      .filter((name) => name.endsWith('.json'))
      .map((name) => [name, readFileSync(join(directory, name), 'utf8')]),
  )
}

const ignorePatterns = ['node_modules/**', 'dist/**', '.wrangler/**', 'worker-configuration.d.ts']

/**
 * Internal secret the tests' Worker holds (`requireAdmin`). It is a throwaway: the real one is
 * a Worker secret, and `.dev.vars`, which holds it locally, is never committed. The tests read
 * it from the binding.
 */
const TestInternalSecret = 'test-internal-secret-not-a-real-one-0123456789abcdef'

export default defineConfig({
  lint: {
    ignorePatterns,
    options: { typeAware: true, typeCheck: true },
  },
  fmt: {
    ignorePatterns,
    singleQuote: true,
    semi: false,
    trailingComma: 'all',
    printWidth: 120,
  },
  // Every test runs inside workerd, with the bindings of wrangler.jsonc served locally by
  // Miniflare. Reading the config, rather than restating the compatibility date and bindings
  // here, keeps the tests on what deploys. The migrations and the contract fixtures are read here,
  // in Node, and handed in as bindings: src/test/setup.ts applies the migrations inside workerd.
  plugins: [
    cloudflareTest(async () => ({
      wrangler: { configPath: './wrangler.jsonc' },
      miniflare: {
        bindings: {
          TEST_MIGRATIONS: await readD1Migrations('./migrations'),
          TEST_ANALYTICS_MIGRATIONS: await readD1Migrations('./migrations-analytics'),
          TEST_ANALYTICS_FIXTURES: contractFixtures('analytics'),
          TEST_FIXTURES: contractFixtures('remote-config'),
          TEST_STORED_FIXTURES: contractFixtures('stored-config'),
          INTERNAL_API_SECRET: TestInternalSecret,
          // Blank whatever api/.dev.vars holds, so a real RevenueCat key on this machine never reaches a
          // test: blank is `not_connected`, and a test that needs a key sets a made-up one itself.
          REVENUECAT_API_KEY: '',
          REVENUECAT_PROJECT_ID: '',
          // Passes wrangler.jsonc as committed, for the test of its settings (src/config.test.ts).
          TEST_WRANGLER: JSON.stringify(experimental_readRawConfig({ config: './wrangler.jsonc' }).rawConfig),
        },
      },
    })),
  ],
  test: {
    include: ['src/**/*.test.ts'],
    setupFiles: ['src/test/setup.ts'],
  },
})
