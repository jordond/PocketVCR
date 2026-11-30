import { cloudflare } from '@cloudflare/vite-plugin'
import { cloudflareTest } from '@cloudflare/vitest-plugin'
import tailwindcss from '@tailwindcss/vite'
import { tanstackRouter } from '@tanstack/router-plugin/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite-plus'
import { readFileSync } from 'node:fs'
import { experimental_readRawConfig } from 'wrangler'

// Vite+ builds, serves, lints, formats and tests the dashboard. `vp dev` runs the SPA and its
// Worker together through the Cloudflare plugin, and the Worker's `API` binding reaches a `kit dev
// api` running beside it. `vp build` writes the SPA to dist/client and the Worker beside it.

const ignorePatterns = [
  'node_modules/**',
  'dist/**',
  '.wrangler/**',
  'worker-configuration.d.ts',
  'src/routeTree.gen.ts',
]

/**
 * Bindings the Worker's tests add: a throwaway secret in place of the one `.dev.vars` holds, and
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
  // Uses one copy of zod for the page and the shared package, which keeps its own
  // under node_modules. Two copies have two settings, and the one in
  // src/lib/zod-config.ts must apply to both.
  resolve: { dedupe: ['zod'] },
  server: {
    // The fonts and the strings the preview prints are the app's own files, outside this package.
    fs: { allow: ['.', '../mobile/core/composeResources/font', '../mobile/core/composeResources/values'] },
  },
  test: {
    // Two runtimes, with none of the build's plugins. The Worker's tests run in workerd
    // with the bindings of wrangler.jsonc served locally, like the api's. The SPA's tests
    // run in Node with a DOM.
    projects: [
      {
        extends: false,
        plugins: [
          cloudflareTest({
            wrangler: { configPath: './wrangler.jsonc' },
            miniflare: {
              bindings: workerTestBindings,
              // No api runs beside the tests. Each test passes its own fake, and this one answers
              // 502 so a test that forgets to fails.
              serviceBindings: { API: () => new Response('no api in the tests', { status: 502 }) },
            },
          }),
        ],
        test: { name: 'worker', include: ['worker/**/*.test.ts'] },
      },
      {
        extends: false,
        plugins: [react()],
        // Allows the app's string files, which the preview reads, and the stored-config fixtures the
        // simulator's tests resolve.
        server: { fs: { allow: ['.', '../mobile/core/composeResources/values', '../contract/stored-config'] } },
        test: { name: 'spa', include: ['src/**/*.test.{ts,tsx}'], environment: 'happy-dom' },
      },
    ],
  },
})
