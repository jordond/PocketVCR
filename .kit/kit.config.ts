import { defineConfig } from '@jordond/kit'

// kit config: values only. Paths are relative to the repo root. https://github.com/jordond/kit
export default defineConfig({
  name: 'pocketvcr',
  toolchain: { root: '.' },
  versions: {
    file: 'libs.versions.toml',
    keys: { ios: 'app-ios-version', android: 'app-android-version' },
  },
  targets: {
    app: { kind: 'kotlin', dir: '.', dev: './kotlin run -m desktop' },
    site: {
      kind: 'astro',
      dir: 'site',
      paths: ['brand/app-icons', 'brand/og.html'],
      // The kind's default lint is `astro check` alone; the script runs it and then `vp lint`.
      lint: 'bun run lint',
      format: 'bun run format',
      test: 'bun run test',
    },
    // The Worker behind api.pocketvcr.com (docs/api.md). Its packages install in api/, as the
    // site's do in site/: there is no root package.json (docs/build.md, "Files").
    api: {
      kind: 'worker',
      dir: 'api',
      paths: ['packages/shared', 'contract'],
      lint: 'bun run lint',
      format: 'bun run format',
      typecheck: 'bun run typecheck',
      test: 'bun run test',
    },
    // The code api/ and, later, the dashboard share. api/ takes it as a file: dependency.
    shared: {
      kind: 'custom',
      dir: 'packages/shared',
      // The catalog and the config fixtures it reads and writes (docs/api.md, "The contract").
      paths: ['contract'],
      lint: 'bun run lint',
      format: 'bun run format',
      typecheck: 'bun run typecheck',
      test: 'bun run test',
    },
  },
  cloudflare: {
    // Read from api/wrangler.jsonc, so the id is written once.
    accountId: 'from-wrangler',
    d1: { main: { name: 'pocketvcr-db', target: 'api', default: true } },
  },
  release: {
    fastlaneDir: 'mobile',
    ios: {
      bundleIds: ['com.pocketvcr'],
      project: 'mobile/ios/module.xcodeproj',
      scheme: 'app',
      output: 'pocketvcr.ipa',
      teamId: '7YZ4RG7YHP',
      xcconfig: 'mobile/ios/Configuration/Config.xcconfig',
      metadata: 'mobile/fastlane/metadata',
    },
    android: {
      packageName: 'com.pocketvcr',
      module: 'mobile/android',
      metadata: 'mobile/fastlane/metadata/android',
    },
  },
  devices: { android: { emulatorArgs: ['-feature', '-HardwareDecoder'] } },
  maestro: {
    dir: 'mobile/maestro',
    version: '2.9.0',
    devices: { ios: 'pvcr-iphone', ipad: 'pvcr-ipad', android: 'pvcr_pixel' },
    suites: {
      qa: { stages: [['smoke'], ['empty']], fixture: 'shelf' },
      shots: { fixture: 'shelf' }, // defaults: tags ['screenshots'], statusBar, mobile/maestro/screenshots
      'qa-picker': { tags: ['picker'], fixture: false },
      screens: { tags: ['screens'], fixture: 'shelf' }, // every screen, by hand only
      'screens-wide': { tags: ['screens-wide'], fixture: 'shelf' }, // the two-pane layouts, on a tablet on its side
      'qa-store': { tags: ['store'], fixture: 'shelf' }, // the store as a guest, by hand only
      'qa-mixtape': { tags: ['mixtape'], fixture: 'mixtape' }, // one tape of three videos, by hand only
    },
  },
  fixtures: {
    dir: 'mobile/fixtures',
    files: [
      { from: 'tapes.db', ios: 'Documents/databases/', android: 'databases/', sqlite: true },
      { from: 'settings.json', ios: 'Documents/store/', android: 'files/store/' },
      { from: 'membership.json', ios: 'Documents/store/', android: 'files/store/' },
      { from: 'membership_override.json', ios: 'Documents/store/', android: 'files/store/' },
      { from: 'videos/', ios: 'Library/Application Support/videos/', android: 'files/videos/' },
      { from: 'labels/', ios: 'Library/Caches/labels/', android: 'cache/labels/' },
    ],
    clear: { ios: ['Library/Caches/exports'], android: ['cache/exports'] },
    prepare: 'mobile/fixtures/prepare.ts',
  },
  shots: {
    project: 'brand/studio.json',
    fonts: [
      { family: 'Bungee', file: 'mobile/core/composeResources/font/bungee_regular.ttf', weight: '400' },
      { family: 'Rubik', file: 'mobile/core/composeResources/font/rubik.ttf', weight: '300 900' },
    ],
    brand: { mark: 'brand/mark.svg', wordmark: 'PocketVCR', color: '#1B1B3A', font: 'Bungee' },
    // The site's Open Graph image at twice its size. `kit og` renders it and scales it down.
    pages: [{ name: 'og', file: 'brand/og.html', width: 2400, height: 1260, scale: 2, background: '#ffd400' }],
  },
})
