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
    },
  },
  fixtures: {
    dir: 'mobile/fixtures',
    files: [
      { from: 'tapes.db', ios: 'Documents/databases/', android: 'databases/', sqlite: true },
      { from: 'settings.json', ios: 'Documents/store/', android: 'files/store/' },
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
  },
})
