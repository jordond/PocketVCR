# Build

The project uses the JetBrains Kotlin Toolchain 0.13.0, which is Amper under a new name. It is
alpha software: every minor release so far has had breaking changes, and its defaults move with
each release. There are no Gradle files and there is no way to apply a Gradle plugin. The full
reference, with sources, is [research/kotlin-toolchain.md](research/kotlin-toolchain.md).

Nothing in this document has been executed. The research environment could not download the
toolchain. Treat each recipe as documented and unverified until phase 0 of the
[roadmap](roadmap.md) has run it.

## Files

| File | Purpose |
|---|---|
| `kotlin`, `kotlin.bat` | Wrapper scripts. They download the pinned toolchain on first use. The IDE reads the version from them. |
| `project.yaml` | The list of modules. |
| `<module>/module.yaml` | Product type, platforms, dependencies and settings for one module. |
| `libs.versions.toml` | Version catalog, referenced as `$libs.name`. `[bundles]` and `[plugins]` are not supported. |
| `iosApp/module.xcodeproj`, `iosApp/src/Info.plist` | All iOS configuration. There is no `settings.ios`. |
| `androidApp/src/AndroidManifest.xml` | All Android manifest entries, including permissions. |
| `iosApp/Configuration/Config.xcconfig` | Base build settings of the iOS app target: team and `MARKETING_VERSION`. |
| `kit.config.ts`, `package.json` | [kit](#releases-with-kit): versions and store releases. |
| `fastlane/Fastfile` | One line that imports kit's shared Fastfile. Run fastlane only through kit. |

## Commands

| Task | Command |
|---|---|
| Build everything | `./kotlin build` |
| Build one module and platform | `./kotlin build -m shared --platform jvm` |
| Run | `./kotlin run -m androidApp`, `-m iosApp`, `-m desktopApp`, `-m webApp` |
| Run on a specific device | `./kotlin run -m iosApp -d <id>`, `./kotlin run -m androidApp -d <adb id>` |
| Test | `./kotlin test`, `./kotlin test -m shared`, `--platform jvm` |
| Android release bundle | `./kotlin package -m androidApp` (R8-minified, signed AAB) |
| Show effective settings | `./kotlin show settings -m shared` |
| Show dependencies | `./kotlin show dependencies -m shared` |
| Clean | `./kotlin clean`, and `./kotlin clean-shared-caches` for the download caches |
| Update the toolchain | `./kotlin update` |

`./kotlin run -m desktopApp` enables Compose Hot Reload by default. Hot reload works on the JVM
target only, which is why the desktop app exists.

iOS builds need macOS with Xcode 16 or later. The iOS release build is `xcodebuild archive`
against `iosApp/module.xcodeproj`, scheme `app`.

## Settings to change first

The toolchain's defaults are below what filmstrip needs. Put shared settings in a template so
every module gets the same values.

```yaml
# templates/common.module-template.yaml
settings:
  kotlin:
    version: 2.4.21          # default is 2.4.20; filmstrip is built with 2.4.21
    serialization: json
  compose:
    enabled: true
    version: 1.12.2          # default is 1.12.1; filmstrip is built with 1.12.2
  android:
    minSdk: 26               # default is 24; filmstrip requires 26
```

```yaml
# shared/module.yaml
apply:
  - //templates/common.module-template.yaml
```

The toolchain documentation recommends pinning the Kotlin version, because the default changes
with each toolchain release. A compiler plugin such as Metro must match the Kotlin version
exactly.

The iOS deployment target must be 16.0 or later. Set it in the Xcode project.

## Recipes

### kotlinx.serialization

```yaml
settings:
  kotlin:
    serialization: json
```

This enables the compiler plugin and adds the runtime and JSON format. It is per module.

### Sharing code between some platforms

```yaml
aliases:
  - nonWeb: [android, iosArm64, iosSimulatorArm64, jvm]
  - mobile: [android, iosArm64, iosSimulatorArm64]

dependencies@nonWeb:
  - $libs.something.without.wasm
```

with source folders `src@nonWeb/` and `src@mobile/` next to `src/`, `src@android/`, `src@ios/`,
`src@jvm/` and `src@wasmJs/`. `expect` declarations go in `src/` and `actual` declarations in the
platform or alias folder. `expect`/`actual` classes need
`freeCompilerArgs: [-Xexpect-actual-classes]`.

Not confirmed: whether a platform may belong to two overlapping aliases that both have source
folders.

### A third-party compiler plugin (Metro)

```yaml
settings:
  kotlin:
    compilerPlugins:
      - id: dev.zacsweers.metro.compiler
        dependency: dev.zacsweers.metro:compiler:<version>
dependencies:
  - dev.zacsweers.metro:runtime:<version>
```

The toolchain documents Metro and Koin as examples. The plugin id and the runtime dependency have
to be supplied by hand, because no Gradle plugin adds them. IDE support is described as
best-effort. The coordinates above are from the toolchain's documentation example and need
checking against the Metro release that matches Kotlin 2.4.21.

### Opting in to an API

```yaml
settings:
  kotlin:
    optIns: [dev.jordond.filmstrip.InternalFilmstripApi]
```

### Repositories

Maven Central and Google are the defaults. Others are declared per module, so they belong in the
template.

```yaml
repositories:
  - mavenLocal
  - https://central.sonatype.com/repository/maven-snapshots/
```

As of 2026-11-11 no filmstrip artifact is published anywhere: 0.1.0 was tagged and never
uploaded, and no snapshot exists yet. Once the filmstrip side publishes `0.1.0-SNAPSHOT`, the
snapshot repository above resolves it. Until then only `mavenLocal` works. `mavenLocal` is the
documented way to consume a library that is installed locally before its release, which is the
alternative when working on filmstrip and the app together.

### Adding a module

Create a directory with a `module.yaml`, list it in `project.yaml`, and depend on it with
`- //path/to/module`. Add `: exported` to expose it to dependants. Every `kmp/lib` must list its
platforms, and a module can only depend on modules that support its platforms.

## Platform notes

**Android**

- A `kmp/lib` module cannot add manifest entries or Android `res`. Declare every permission,
  provider and resource in `androidApp`. Manifests of external AAR dependencies are expected to
  merge through the Android Gradle Plugin build that the toolchain runs internally. This matters
  for filmstrip's App Startup initialiser and was not verified.
- Release builds always run R8. Keep rules go in `androidApp/proguard-rules.pro`.
- Signing is configured with `settings.android.signing` and a properties file.
  `./kotlin tool generate-keystore` creates a keystore.
- No product flavours, build config fields, manifest placeholders, instrumented tests or Android
  Lint.

**iOS**

- The entry point is a `@main` struct in a Swift file in `iosApp/src/`.
- Usage description strings go in `iosApp/src/Info.plist` by hand. This app will need
  `NSPhotoLibraryUsageDescription` for the device grid and `NSPhotoLibraryAddUsageDescription` for
  saving to the gallery.
- Swift can call Kotlin. Kotlin cannot see Swift declarations. Platform frameworks such as Photos
  and AVFoundation are available to Kotlin directly, so PhotoKit can be used from `src@ios`.
- Swift Package Manager dependencies are supported as of 0.13. CocoaPods is not supported.
- All Kotlin is linked into one framework named `KotlinModules`.
- Only arm64 devices and arm64 simulators. This matches filmstrip.

**Web**

- `./kotlin run -m webApp` starts a development server. `./kotlin build` produces a static bundle.
- npm dependencies cannot be declared directly. npm dependencies declared by a Kotlin library are
  downloaded and packed, according to the documentation. filmstrip's web backend relies on this
  for `mediabunny`.

**Desktop**

- Output is an executable JAR. There is no installer packaging. This is acceptable because
  desktop is for development only.
- filmstrip's desktop backend needs `ffmpeg` and `ffprobe` version 8.0 or later on the `PATH`, or
  pointed to with `FILMSTRIP_FFMPEG` and `FILMSTRIP_FFPROBE`. Each developer installs these.
- FileKit on desktop needs `FileKit.init(appId)` at startup.

## Tooling that Gradle projects have and this one does not

| Need | Status | Option |
|---|---|---|
| Formatting and lint | Nothing built in. Spotless and the Gradle ktlint and detekt plugins cannot be used. | Run the standalone `ktlint` binary in CI and as a pre-commit step. |
| Coverage | Nothing built in. | A JaCoCo or Kover agent on JVM tests only, unverified. |
| Compose previews | Depend on the IDE plugins. Not confirmed for common code in a toolchain project. | `@DevelopmentEntryPoint` with hot reload on desktop is the documented alternative. |
| Code generation hooks | None in YAML. | KSP is supported, but its output is not visible to common code. |

## IDE

IntelliJ IDEA 2026.2.3 or later with the "Kotlin Toolchain" plugin. Android Studio support is
mentioned in release notes and its level was not confirmed.

## Continuous integration

A workflow needs no JDK setup step: the wrapper downloads its own runtime and the toolchain
provisions the JDK.

```yaml
jobs:
  build:
    strategy:
      matrix:
        os: [ubuntu-latest, macos-latest]   # iOS targets need macOS
    runs-on: ${{ matrix.os }}
    steps:
      - uses: actions/checkout@v5
      - uses: actions/cache@v4
        with:
          path: |
            ~/.cache/JetBrains/Kotlin
            ~/Library/Caches/JetBrains/Kotlin
          key: kotlin-${{ runner.os }}-${{ hashFiles('kotlin', 'libs.versions.toml', '**/module.yaml') }}
      - run: ./kotlin build
      - run: ./kotlin test
```

Not confirmed: what `./kotlin build` does with iOS targets on a Linux runner. Use `--platform`
filters or separate jobs if it fails.

## Releases with kit

[kit](https://github.com/jordond/kit) (`@jordond/kit`, a dev dependency) owns versions and store
releases. Run `bun install`, then `kit init` (copies `.env.example` to `.env` and downloads the
toolchain), then `kit doctor`.

| Task | Command |
|---|---|
| Test, build | `kit test`, `kit build` (`./kotlin test`, `./kotlin build`) |
| Desktop with hot reload | `kit dev app` |
| Signed release AAB | `kit build app --release` (signing as configured in the module) |
| Show versions | `kit version show` |
| Bump a version | `kit version bump patch --platform ios\|android\|all` |
| Release | `kit release android --track internal`, `kit release ios --track internal` |
| iOS signing (match) | `kit release certs`, `kit release certs --add` once for a new app |
| Anything else | `kit kotlin <args>` runs `./kotlin` |

Version names live in `libs.versions.toml` (`app-android-version`, `app-ios-version`). `kit version
bump` also rewrites their copies, `versionName` in `androidApp/module.yaml` and `MARKETING_VERSION` in
`iosApp/Configuration/Config.xcconfig`, in the same commit, and releases fail if they differ. Build
numbers are never committed: each release takes the store's highest plus one.

`kit release android` runs `./kotlin package -m androidApp` with `versionName`, `versionCode` and
signing written into `androidApp/module.yaml` for that build only, then uploads to Play. `kit release
ios` archives the `app` scheme with match's App Store profile (the Release configuration signs
manually) and uploads to TestFlight or the App Store. Secrets come from `.env` locally, or from the
repository secrets in the `distribute` workflow (Actions → distribute → platform, track). The names
are in `.env.example`.

The first upload to each store has no previous build number: pass `--code 1` or `--build 1`. Google
Play also needs the first bundle uploaded by hand before its API accepts one, and while the Play app
is a draft, releases need `--draft`.

## If the toolchain blocks the project

There is no Gradle interop in this version. The fallback is to migrate to Gradle. The source
layout maps directly (`src` to `commonMain`, `src@android` to `androidMain`, and so on), and
brewd and whalesay are working Gradle references for the same stack.
