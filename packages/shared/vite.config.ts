import { defineConfig } from 'vite-plus'

// Vite+ lints, formats and tests this package, in the house style of site/ and api/.
// The package is TypeScript source with no build: whatever imports it compiles it.
const ignorePatterns = ['node_modules/**']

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
    include: ['src/**/*.test.ts'],
  },
})
