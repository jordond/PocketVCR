import kit from '@jordond/kit/vite'
import { defineConfig } from 'vite-plus'

// kit's preset, plus one rule off: a command line here groups each flag with its value as a spread
// array, one group a line.
export default defineConfig({
  ...kit,
  lint: { ...kit.lint, rules: { 'unicorn/no-useless-spread': 'off' } },
})
