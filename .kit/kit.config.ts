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
    },
    android: {
      packageName: 'app.bekindrewind',
      module: 'androidApp',
    },
  },
})
