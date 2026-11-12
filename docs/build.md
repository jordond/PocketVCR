# Build

The project uses the JetBrains Kotlin Toolchain 0.13.0, which is Amper under a new name. It is
alpha software: every minor release so far has had breaking changes, and its defaults move with
each release. There are no Gradle files and there is no way to apply a Gradle plugin. The full
reference, with sources, is [research/kotlin-toolchain.md](research/kotlin-toolchain.md).

Most of this document was written before the toolchain had been run. Verified since, on
2026-11-11: the pinned versions under "Settings to change first", "Repositories", and "A third-party
compiler plugin (Metro)". Treat every
other recipe as documented and unverified until phase 0 of the [roadmap](roadmap.md) has run it.

## Files

| File | Purpose |
|---|---|
| `kotlin`, `kotlin.bat` | Wrapper scripts. They download the pinned toolchain on first use. The IDE reads the version from them. |
| `project.yaml` | The list of modules. |
| `<module>/module.yaml` | Product type, platforms, dependencies and settings for one module. |
| `libs.versions.toml` | Version catalog, referenced as `$libs.name`. `[bundles]` and `[plugins]` are not supported. |
| `iosApp/module.xcodeproj`, `iosApp/src/Info.plist` | All iOS configuration. There is no `settings.ios`. |
| `androidApp/src/AndroidManifest.xml` | All Android manifest entries, including permissions. |
| `iosApp/Configuration/Config.xcconfig` | Base build settings of the iOS app target: team, `MARKETING_VERSION` and `CODE_SIGN_ENTITLEMENTS`. |
| `iosApp/Configuration/app.entitlements` | The app's entitlements: background GPU access for exports. The App ID needs the capability, and the release provisioning profile has to be regenerated with it, or signing fails. |
| `.kit/kit.config.ts`, `.kit/package.json` | [kit](#releases-with-kit): lint, versions and store releases. kit and its config live in `.kit/`, not the root: a root `package.json` breaks the toolchain's Wasm test setup, which runs `pnpm add` below it. |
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

Verified on 2026-11-11 with toolchain 0.13.0: one alias, `nonWeb`, with a `src@nonWeb/` folder that
holds an `actual` for an `expect` in `src/`, beside a second `actual` in `src@wasmJs/`. It compiles
for Android, iOS, JVM and Wasm.

Not confirmed: whether a platform may belong to two overlapping aliases that both have source
folders.

### A third-party compiler plugin (Metro)

```yaml
settings:
  kotlin:
    compilerPlugins:
      - id: dev.zacsweers.metro.compiler
        dependency: dev.zacsweers.metro:compiler:1.4.5
dependencies:
  - $libs.metro.runtime
  - $libs.metrox.viewmodel
  - $libs.metrox.viewmodel.compose
```

Verified on 2026-11-11 with toolchain 0.13.0 (spike 0.4): Metro 1.4.5 with Kotlin 2.4.21 generates
the graph for Android, iOS, JVM and Wasm. The plugin id and the runtime dependency have to be
supplied by hand, because no Gradle plugin adds them. The plugin's version is written in
`shared/module.yaml` and must be kept equal to `metro` in `libs.versions.toml`; a catalog
reference in `compilerPlugins` was not tried. No plugin options are needed. IDE support is
described as best-effort and was not looked at.

### DataStore

```yaml
dependencies:
  - $libs.androidx.datastore.core
  - $libs.androidx.datastore.core.okio
  - $libs.okio
```

Verified on 2026-11-11 with toolchain 0.13.0: DataStore 1.3.0 resolves and compiles for Android,
iOS, JVM and Wasm. `datastore-core-okio` publishes no Android variant and the toolchain takes its
JVM one on Android, as it does for stateholder. Okio is declared because the app names its types;
`okio` in `libs.versions.toml` is the version DataStore 1.3.0 asks for. Which artifact holds what
is in [architecture.md](architecture.md), "Persistence".

### Room

```yaml
dependencies:
  - $libs.room.runtime
dependencies@nonWeb:
  - $libs.sqlite.bundled
settings:
  kotlin:
    freeCompilerArgs: [-Xexpect-actual-classes]
    ksp:
      processors:
        - $libs.room.compiler
      processorOptions:
        room.schemaLocation: ./schemas
```

Verified on 2026-11-11 with toolchain 0.13.0 (spike 0.9): Room 3.0.3 (`androidx.room3`) and
`sqlite-bundled` 2.7.1 build for Android, iOS, JVM and Wasm. The database class and its
`expect object` constructor are in `src/`; KSP writes the `actual` for each target. The schema is
written to `shared/schemas` and is committed. Run on the JVM, the iOS simulator and the Android
emulator, not on a real phone.

### Opting in to an API

```yaml
settings:
  kotlin:
    optIns: [dev.jordond.filmstrip.InternalFilmstripApi]
```

### Repositories

Maven Central and Google are the defaults, and the app needs no other. A repository is declared
per module, so one that is ever needed belongs in the template:

```yaml
repositories:
  - mavenLocal
```

filmstrip is the release `0.2.0` from Maven Central, which has the shuttle and the public
`toImageBitmap`. Before that release the app built against a local build of filmstrip from Maven
local, which CI could not resolve. What was learned about repositories with toolchain 0.13.0
(spike 0.1, 2026-11-11), for the next time a library has to be used before it is released:

- **A release resolves from Maven Central with no extra repository.**
- **A local build resolves from Maven local under a release-style version** such as
  `0.1.0-local1`, published with `publishToMavenLocal` with the version overridden and signing
  switched off. CI cannot build while this is in place.
- **A `-SNAPSHOT` dependency that publishes Compose resources does not resolve.** The toolchain
  fails with "Unable to download checksums of file ...-kotlin_resources.kotlin_resources.zip".
  From the Sonatype snapshot repository it requests that one file under its `-SNAPSHOT` name and
  not the timestamped name the repository stores, and gets a 404. From Maven local it does not
  look in `~/.m2` for that file and asks the remote repositories instead. Every other file of a
  snapshot resolves. `filmstrip-compose` and `filmstrip-io-filekit-compose` each publish such an
  archive (it is empty), for iOS and web, and the toolchain resolves all platforms' variants even
  for an Android build.
- `mavenLocal` listed beside a remote repository that also has the version was seen to take
  files from the remote one. Do not list the snapshot repository while working from Maven local.
- `file://` repository URLs are ignored and `http://` ones are refused.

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
- The video grid needs `READ_MEDIA_VIDEO`, `READ_MEDIA_VISUAL_USER_SELECTED` and
  `READ_EXTERNAL_STORAGE` (to API 32) in `androidApp/src/AndroidManifest.xml`. They are also its
  switch: without them the app lists nothing and Add a video opens the system picker.
  Google Play asks for a declaration for `READ_MEDIA_VIDEO`.
- Kodio needs the application context before its first player:
  `AndroidAudioSystem.setApplicationContext`, called from `KodioPlatform.android.kt`. Kodio logs
  through kotlin-logging, and the toolchain takes that library's JVM variant on Android, which
  looks for slf4j when it is first used. Without `org.slf4j:slf4j-api` among the Android
  dependencies the first sound ends the app with `NoClassDefFoundError`.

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
| Formatting and lint | Nothing built in. Spotless and the Gradle ktlint and detekt plugins cannot be used. | The standalone `ktlint` binary through `kit lint` and `kit format`, in CI and as a pre-commit hook. See [Lint and format](#lint-and-format). |
| Coverage | Nothing built in. | A JaCoCo or Kover agent on JVM tests only, unverified. |
| Compose previews | Depend on the IDE plugins. Not confirmed for common code in a toolchain project. | `@DevelopmentEntryPoint` with hot reload on desktop is the documented alternative. |
| Code generation hooks | None in YAML. | KSP is supported, but its output is not visible to common code. An `expect` in common code with a generated `actual` per target works (Room). |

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

## Lint and format

`kit lint` runs [ktlint](https://pinterest.github.io/ktlint/) over every `.kt` and `.kts` file outside
`build/`; `kit format` (or `kit lint --fix`) rewrites them. The style is `.editorconfig`: 2-space
indent, 120 columns, trailing commas, with ktlint's function-naming rule relaxed for `@Composable`
functions and its property-naming and filename rules off.

ktlint is pinned in `mise.toml`. Install it with `mise install`, or `brew install ktlint` for the
same version. `lefthook.yml` runs `kit lint --staged --fix` before each commit, on the staged Kotlin
files only: install lefthook (`brew install lefthook`) and run `lefthook install` once per clone.
`kit doctor` reports a missing ktlint, mise or hook. The `ci` workflow runs `kit lint`, then the JVM
and Android tests and a JVM, Android and Wasm build, on Linux. iOS is only compiled by `distribute`.

## Releases with kit

[kit](https://github.com/jordond/kit) (`@jordond/kit`, a dev dependency) owns versions and store
releases. Run `bun install --cwd .kit`, then `kit init` (copies `.env.example` to `.env` and
downloads the toolchain), then `kit doctor`. `kit` is `.kit/node_modules/.bin/kit`; install it
globally (`bun add -g @jordond/kit`) to type just `kit`, which runs this repo's pinned copy.

| Task | Command |
|---|---|
| Test, build | `kit test`, `kit build` (`./kotlin test`, `./kotlin build`) |
| Lint, format | `kit lint`, `kit format` (`ktlint`, `ktlint -F`) |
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
