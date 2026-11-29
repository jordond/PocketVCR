import { defineConfig } from '@playwright/test'
import { VIEWS } from './test/visual/pages'

const PORT = 4329

// Configures the visual tests: run `bun run test:visual` after `kit build site`. They
// serve dist/ the way the preview's screenshots do. Reduced motion puts every stage and
// the deck on its rest frame.
export default defineConfig({
  testDir: './test/visual',
  testMatch: '*.visual.ts',
  fullyParallel: true,
  forbidOnly: !!process.env.CI,
  retries: 0,
  reporter: process.env.CI ? [['github'], ['html', { open: 'never' }]] : 'list',
  snapshotPathTemplate: '{testDir}/__screenshots__/{arg}-{projectName}-{platform}{ext}',
  expect: {
    toHaveScreenshot: {
      // Antialiasing noise stays well under this; a moved block or a lost rule is far over it.
      maxDiffPixels: 500,
      animations: 'disabled',
      caret: 'hide',
      scale: 'css',
    },
  },
  use: {
    baseURL: `http://127.0.0.1:${PORT}`,
    browserName: 'chromium',
    reducedMotion: 'reduce',
  },
  projects: VIEWS.map((view) => ({
    name: view.name,
    use: { viewport: { width: view.width, height: view.height }, deviceScaleFactor: view.scale },
  })),
  webServer: {
    command: `bun scripts/preview.ts serve ${PORT}`,
    url: `http://127.0.0.1:${PORT}/`,
    reuseExistingServer: !process.env.CI,
  },
})
