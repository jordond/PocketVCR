import { defineConfig } from '@jordond/kit'

// kit config: values only. Paths are relative to the repo root. https://github.com/jordond/kit
export default defineConfig({
  name: 'bekindrewind',
  toolchain: { root: '.' },
  versions: {
    file: 'libs.versions.toml',
    keys: { ios: 'app-ios-version', android: 'app-android-version' },
  },
  targets: {
    app: { kind: 'kotlin', dir: '.', dev: './kotlin run -m desktopApp' },
  },
  release: {
    ios: {
      bundleIds: ['app.bekindrewind'],
      project: 'iosApp/module.xcodeproj',
      scheme: 'app',
      output: 'bekindrewind.ipa',
      teamId: '7YZ4RG7YHP',
      xcconfig: 'iosApp/Configuration/Config.xcconfig',
      metadata: 'fastlane/metadata',
    },
    android: {
      packageName: 'app.bekindrewind',
      module: 'androidApp',
      metadata: 'fastlane/metadata/android',
    },
  },
  devices: { android: { emulatorArgs: ['-feature', '-HardwareDecoder'] } },
  maestro: {
    dir: 'maestro',
    version: '2.9.0',
    devices: { ios: 'bkr-iphone', ipad: 'bkr-ipad', android: 'bkr_pixel' },
    suites: {
      qa: { stages: [['smoke'], ['empty']], fixture: 'shelf' },
      shots: { fixture: 'shelf' }, // defaults: tags ['screenshots'], statusBar, maestro/screenshots
      'qa-picker': { tags: ['picker'], fixture: false },
    },
  },
  fixtures: {
    dir: 'fixtures',
    files: [
      { from: 'tapes.db', ios: 'Documents/databases/', android: 'databases/', sqlite: true },
      { from: 'settings.json', ios: 'Documents/store/', android: 'files/store/' },
      { from: 'videos/', ios: 'Library/Application Support/videos/', android: 'files/videos/' },
      { from: 'labels/', ios: 'Library/Caches/labels/', android: 'cache/labels/' },
    ],
    clear: { ios: ['Library/Caches/exports'], android: ['cache/exports'] },
    prepare: 'fixtures/prepare.ts',
  },
  shots: {
    project: 'brand/studio.json',
    fonts: [
      { family: 'Bungee', file: 'shared/composeResources/font/bungee_regular.ttf', weight: '400' },
      { family: 'Rubik', file: 'shared/composeResources/font/rubik.ttf', weight: '300 900' },
    ],
    brand: { mark: 'brand/mark.svg', wordmark: 'Be Kind Rewind', color: '#1B1B3A', font: 'Bungee' },
  },
})
