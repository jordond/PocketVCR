import { cloudflare } from '@cloudflare/vite-plugin'
import { cloudflareTest } from '@cloudflare/vitest-plugin'
import tailwindcss from '@tailwindcss/vite'
import { tanstackRouter } from '@tanstack/router-plugin/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite-plus'
import { readFileSync } from 'node:fs'
import { experimental_readRawConfig } from 'wrangler'

// Vite+ builds, serves, lints, formats and tests the dashboard. `vp dev` runs the SPA and its Worker
// together through the Cloudflare plugin, the Worker's `API` binding reaching a `kit dev api` running
// beside it. `vp build` writes the SPA to dist/client and the Worker beside it.

const ignorePatterns = [
  'node_modules/**',
  'dist/**',
  '.wrangler/**',
  'worker-configuration.d.ts',
  'src/routeTree.gen.ts',
]

/**
 * The bindings the Worker's tests add: a throwaway secret in place of the one `.dev.vars` holds, and
 * wrangler.jsonc and public/_headers as committed, for the tests of their settings (workerd has no
 * file system). Each test passes its own fake `API` and `ASSETS`.
 */
const workerTestBindings = {
  INTERNAL_API_SECRET: 'test-internal-secret-not-a-real-one-0123456789abcdef',
  TEST_WRANGLER: JSON.stringify(experimental_readRawConfig({ config: './wrangler.jsonc' }).rawConfig),
  TEST_HEADERS: readFileSync('./public/_headers', 'utf8'),
}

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
  plugins: [
    tanstackRouter({ target: 'react', autoCodeSplitting: true, routeFileIgnorePattern: '\\.test\\.' }),
    react(),
    tailwindcss(),
    cloudflare(),
  ],
  // One copy of zod for the page and the shared package, which keeps its own under node_modules: two
  // copies are two settings, and the one in src/lib/zod-config.ts must hold for both.
  resolve: { dedupe: ['zod'] },
  server: {
    // The fonts are the app's own files, outside this package (docs/design-system.md, "Typography").
    fs: { allow: ['.', '../mobile/core/composeResources/font'] },
  },
  test: {
    // Two runtimes, none of the build's plugins: the Worker's tests run in workerd with the bindings
    // of wrangler.jsonc served locally, as the api's do. The SPA's in Node with a DOM.
    projects: [
      {
        extends: false,
        plugins: [
          cloudflareTest({
            wrangler: { configPath: './wrangler.jsonc' },
            miniflare: {
              bindings: workerTestBindings,
              // No api runs beside the tests: each passes a fake of its own, and this one answers
              // 502 so a test that forgets it fails.
              serviceBindings: { API: () => new Response('no api in the tests', { status: 502 }) },
            },
          }),
        ],
        test: { name: 'worker', include: ['worker/**/*.test.ts'] },
      },
      {
        extends: false,
        plugins: [react()],
        // The app's string files, which app-strings.test.ts holds the preview's copies against, and
        // the stored-config fixtures the simulator's tests resolve.
        server: { fs: { allow: ['.', '../mobile/core/composeResources/values', '../contract/stored-config'] } },
        test: { name: 'spa', include: ['src/**/*.test.{ts,tsx}'], environment: 'happy-dom' },
      },
    ],
  },
})
