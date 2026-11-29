import { defineConfig } from 'vite-plus'

// Vite+ lints and formats the repo's kit commands, in the house style of site/ and api/. kit runs
// the commands with Bun, so their tests (test/) run under `bun test`, not Vite+.
const ignorePatterns = ['node_modules/**']

export default defineConfig({
  lint: {
    ignorePatterns,
    options: { typeAware: true, typeCheck: true },
    // A command line here groups each flag with its value as a spread array, one group a line.
    rules: { 'unicorn/no-useless-spread': 'off' },
  },
  fmt: {
    ignorePatterns,
    singleQuote: true,
    semi: false,
    trailingComma: 'all',
    printWidth: 120,
  },
})
