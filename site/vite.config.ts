import { defineConfig } from 'vite-plus'

// Vite+ lints, formats and tests the .ts, .mjs, .css and .json files here. Astro builds the site
// with its own Vite and does not read this file. `astro check` covers the .astro files, which
// oxlint and oxfmt cannot parse.
const ignorePatterns = ['dist/**', '.astro/**', '.wrangler/**', '**/*.astro', 'worker-configuration.d.ts']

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
  test: {
    include: ['test/**/*.test.ts'],
  },
})
