# Build

The project uses the JetBrains Kotlin Toolchain 0.14.1, which is Amper under a new name. It is
alpha software: every minor release so far has had breaking changes, and its defaults move with
each release. There are no Gradle files and there is no way to apply a Gradle plugin. Two other kinds of plugin do run: a Maven plugin, on a JVM-only module (`jvm/app` or `jvm/lib`, which the toolchain calls a prototype), and a plugin of the toolchain's own, a `jvm/amper-plugin` module with a `plugin.yaml` whose tasks become commands (`./kotlin do <name>`) and checks (`./kotlin check <name>`). The licence list is made by one of the second kind (`tools/licences/README.md`), and so are `BuildValues`, `AndroidBuildValues` and `IosBuildValues`, the values the app is built with: kit's plugin, from `release.buildValues` in `.kit/kit.config.ts` and the manifest `kit release build-values` writes to `.kit/build-values.properties`.

Most of this document was written before the toolchain had been run. Verified since, on
2026-11-11: the pinned versions under "Settings to change first", "Repositories", and "A third-party
compiler plugin (Metro)". Treat every
other recipe as documented and unverified until it has been run.

## Files

| File | Purpose |
|---|---|
| `kotlin`, `kotlin.bat` | Wrapper scripts. They download the pinned toolchain on first use. The IDE reads the version from them. |
| `project.yaml` | The list of modules. |
| `<module>/module.yaml` | Product type, platforms, dependencies and settings for one module. |
| `libs.versions.toml` | Version catalog, referenced as `$libs.name`. `[bundles]` and `[plugins]` are not supported. |
| `mobile/ios/module.xcodeproj`, `mobile/ios/src/Info.plist` | All iOS configuration. There is no `settings.ios`. |
| `mobile/android/src/AndroidManifest.xml` | All Android manifest entries, including permissions. |
| `mobile/ios/Configuration/Config.xcconfig` | Base build settings of the iOS app target: team, `MARKETING_VERSION` and `CODE_SIGN_ENTITLEMENTS`. |
| `mobile/ios/Configuration/app.entitlements` | The app's entitlements: background GPU access for exports. The App ID needs the capability, and the release provisioning profile has to be regenerated with it, or signing fails. |
| `.kit/kit.config.ts`, `.kit/package.json` | [kit](#releases-with-kit): lint, versions, store releases, on-device QA and store screenshots. kit and its config live in `.kit/`, not the root: a root `package.json` breaks the toolchain's Wasm test setup, which runs `pnpm add` below it. |
| `mobile/fastlane/Fastfile` | One line that imports kit's shared Fastfile. Run fastlane only through kit. |
| `mobile/maestro/` | The Maestro flows that `kit qa` and `kit shots` run. Its `README.md` has the rules for writing a flow. |
| `mobile/fixtures/` | The four [fixtures](#qa-and-store-screenshots-with-kit) that kit copies into the installed app before a run: `shelf`, `full-shelf`, `mixtape` and `showcase`. Its `README.md` says how to rebuild them. |
| `brand/store/`, `brand/mark.svg` | The store screenshots, one HTML page per slide that `kit shots export` renders at each store size (`shots.slides`), and the brand mark. The mark is generated. |
| `brand/app-icons/`, `.kit/commands/icons.ts` | The two masters and the recipes of the app icons, and the kit command that writes every icon file from them: `kit icons`. `brand/README.md` describes them. |
| `mobile/fastlane/metadata/`, `mobile/fastlane/screenshots/` | The store listing: text and exported screenshots for the App Store, and both for Google Play under `mobile/fastlane/metadata/android/`. The text is a draft. |

## Commands

| Task | Command |
|---|---|
| Build everything | `./kotlin build` |
| Build one module and platform | `./kotlin build -m shared --platform jvm` |
| Run | `./kotlin run -m android`, `-m ios`, `-m desktop`, `-m web` |
| Run on a specific device | `./kotlin run -m ios -d <id>`, `./kotlin run -m android -d <adb id>` |
| Test | `./kotlin test`, `./kotlin test -m shared`, `--platform jvm` |
| Android release bundle | `./kotlin package -m android` (R8-minified, signed AAB) |
| Show effective settings | `./kotlin show settings -m shared` |
| Show dependencies | `./kotlin show dependencies -m shared` |
| Clean | `./kotlin clean`, and `./kotlin clean-shared-caches` for the download caches |
| Update the toolchain | `./kotlin update` |

`./kotlin run -m desktop` enables Compose Hot Reload by default. Hot reload works on the JVM
target only, which is why the desktop app exists.

iOS builds need macOS with Xcode 26 or later. The iOS release build is `xcodebuild archive`
against `mobile/ios/module.xcodeproj`, scheme `app`.

The scheme's name is fixed by the toolchain: every iOS build runs `xcodebuild -scheme app`, and
writes a default `xcshareddata/xcschemes/app.xcscheme` when there is none. The schemes folder is
ignored by git: Android Studio's Kotlin Multiplatform plugin deletes `app.xcscheme` when it opens
the project and stages the deletion, and the next iOS build writes the file back. Do not rename
the scheme in Xcode's Manage Schemes: a renamed copy is a second scheme beside the one the
toolchain puts back.

## Settings to change first

The toolchain's defaults are below what filmstrip needs. Put shared settings in a template so
every module gets the same values.

```yaml
# templates/common.module-template.yaml
settings:
  kotlin:
    version: <version>       # the file holds the pinned version
    serialization: enabled
  compose:
    enabled: true
    version: <version>       # the file holds the pinned version
  android:
    minSdk: 26               # default is 24; filmstrip requires 26
```

```yaml
# mobile/core/module.yaml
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
    serialization: enabled

dependencies:
  - $kotlin.serialization.json
```

The setting enables the compiler plugin and adds the runtime, and the dependency adds the JSON
format. It is per module. Toolchain 0.14 deprecated the older `serialization: json`.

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

Verified on 2026-11-14 with toolchain 0.13.0: a platform may belong to two overlapping aliases
that both have source folders. `android` and the iOS targets are in `nonWeb` and in `mobile`.

### RevenueCat (`purchases-kmp`)

Verified on 2026-11-14 with `purchases-kmp-core` 4.1.0:

- It publishes Android, iOS and watchOS only, so it is a `dependencies@mobile` entry and its code
  lives in `src@mobile/`. Desktop and web get an implementation of ours that sells nothing.
- From 3.0 the iOS artifact carries RevenueCat's Swift code. Nothing is added to the Xcode
  project: no Swift package and no `PurchasesHybridCommon`.
- The app links as it is, because Xcode supplies the Swift runtime. The Kotlin/Native test binary
  does not, and fails with undefined `swiftCompatibility56` and `swiftCompatibilityConcurrency`
  symbols. `settings@iosSimulatorArm64` and `settings@iosArm64` in `mobile/core/module.yaml` pass
  the library paths with `-linker-option`. The paths assume Xcode at `/Applications/Xcode.app`.
- Android needs `launchMode` `standard` or `singleTop` on the activity, and
  `androidx.startup.InitializationProvider` left in the manifest.

### Sentry (`sentry-kotlin-multiplatform`)

Verified on 2026-11-24 with `sentry-kotlin-multiplatform` 0.30.0 and Sentry Cocoa 9.35.0, on the
iOS simulator and an Android 36 emulator:

- Sentry's Gradle plugins (setup and symbol upload) can't be used here. The manual setup works: the
  Maven artifact under `dependencies@mobile`, and the Cocoa SDK as a `swiftPackage` under
  `dependencies@ios` in `mobile/core/module.yaml`. The toolchain refuses a Swift package under
  `@mobile`, because that alias includes Android. Keep the Cocoa version at the one the sentry-kmp
  release was built against (its README's compatibility table).
- The Swift package makes the toolchain write `mobile/ios/KotlinMultiplatformLinkedPackage/`, an
  `app` scheme and the package wiring in `project.pbxproj`. Commit them along with `Package.resolved`.
- `Sentry.framework` is embedded dynamically and carries its own `PrivacyInfo.xcprivacy`. The app's
  privacy manifest needs no Sentry entries.
- The Kotlin/Native test binary links Sentry with no extra linker options.
- Android: `io.sentry.auto-init` is `false` in the manifest, so the app decides when Sentry starts.
  R8 needs no keep rules.
- Unhandled Kotlin exceptions reach Sentry on both platforms. On iOS they arrive as
  `kotlin.IllegalStateException` with the message intact. In a debug build, Kotlin/Native
  symbolicating the crash blocks the main thread long enough to also report an App Hang.
- Symbols: `release.ios.sentry` and `release.android.sentry` in `.kit/kit.config.ts` make
  `kit release` upload them with `SENTRY_AUTH_TOKEN` (in the `distribute` workflow, the release
  environment's secret). The token is required: a release without it stops before the build.
  - iOS: the archive's dSYMs. Whether the Kotlin framework's dSYM is among them is checked on the
    first internal build.
  - Android, without the Gradle plugin: before the build kit writes `io.sentry.ProguardUuids=<uuid>`
    to `mobile/android/assets/sentry-debug-meta.properties` (gitignored), which the toolchain packs
    into the bundle's assets, and after it runs `sentry proguard upload` on the R8 mapping with that
    UUID. By hand: `sentry proguard upload <mapping.txt> --uuid <uuid>`, with the mapping at
    `build/tasks/_android_bundleAndroid/gradle-project/build/_mobile_android/outputs/mapping/release/mapping.txt`.
- Startup: Sentry is started by `CrashReportingInitializer` (App Startup, after FileKit's, whose
  context `debugBuild` reads) and by the app delegate on iOS. On Android it calls `SentryAndroid.init`
  itself, because sentry-kmp's init needs a context its own content provider sets, and that provider
  runs after App Startup's. The common `beforeSend` can't change an exception's message (sentry-kmp
  copies only some fields back to the native event), so the scrubbing hooks are set on each
  platform's own options.
- Size: the arm64 Android download grows by about 660 KB (9.44 MB to 10.10 MB, `bundletool get-size`).

### Ktor

```yaml
settings:
  ktor:
    enabled: true
    version: <version>       # mobile/core/module.yaml holds the pinned version

dependencies@mobile:
  - $ktor.client.core

dependencies@android:
  - $ktor.client.okhttp

dependencies@ios:
  - $ktor.client.darwin

test-dependencies@mobile:
  - $ktor.client.mock
```

Verified on 2026-11-21 with toolchain 0.14.1 and Ktor 3.6.1:

- The setting applies the Ktor BOM and adds the `$ktor.*` entries to the built-in catalog, so
  nothing goes in `libs.versions.toml`. The entries are the artifact names in dots:
  `ktor-client-core` is `$ktor.client.core`.
- The version is pinned, as serialization's is. 3.6.1 asks for kotlinx-coroutines 1.11.0, the
  version the other libraries resolve, so the toolchain does not warn that it is overridden.
- Only the phones ask the api, so the client is a `dependencies@mobile` entry and the
  source that uses it lives in `src@mobile/`. Desktop and web link no Ktor.
- The body is read as text and handed to `RemoteConfig.parse`, so neither content negotiation nor
  the JSON serializer is linked.
- `kit kotlin do licences` after a change here: CI's `licencesFresh` fails on a stale list.

### A third-party compiler plugin (Metro)

```yaml
settings:
  kotlin:
    compilerPlugins:
      - id: dev.zacsweers.metro.compiler
        dependency: dev.zacsweers.metro:compiler:1.6.0
dependencies:
  - $libs.metro.runtime
  - $libs.metrox.viewmodel
  - $libs.metrox.viewmodel.compose
```

Verified on 2026-11-11 with toolchain 0.13.0: Metro 1.4.5 with Kotlin 2.4.21 generates
the graph for Android, iOS, JVM and Wasm. The plugin id and the runtime dependency have to be
supplied by hand, because no Gradle plugin adds them. The plugin's version is written in
`mobile/core/module.yaml` and must be kept equal to `metro` in `libs.versions.toml`. A catalog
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
JVM one on Android, as it does for stateholder. Okio is declared because the app names its types, and
`okio` in `libs.versions.toml` is the version DataStore 1.3.0 asks for.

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

Verified on 2026-11-11 with toolchain 0.13.0: Room 3.0.3 (`androidx.room3`) and
`sqlite-bundled` 2.7.1 build for Android, iOS, JVM and Wasm. The database class and its
`expect object` constructor are in `src/`, and KSP writes the `actual` for each target. The schema is
written to `mobile/core/schemas` and is committed. Run on the JVM, the iOS simulator and the Android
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

filmstrip is a release from Maven Central, at the version in `libs.versions.toml`. It has the
shuttle, audio effects, the public `toImageBitmap`, `keyFrameInterval` on `ExportSpec`, the tape settle and the exact crop. Before release `0.2.0` the app built against a local build of filmstrip from Maven
local, which CI could not resolve. What was learned about repositories with toolchain 0.13.0
(2026-11-11), for the next time a library has to be used before it is released:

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
  provider and resource in `android`. Manifests of external AAR dependencies are expected to
  merge through the Android Gradle Plugin build that the toolchain runs internally. This matters
  for filmstrip's App Startup initialiser and was not verified.
- Release builds always run R8. Keep rules go in `mobile/android/proguard-rules.pro`.
- Signing is configured with `settings.android.signing` and a properties file.
  `./kotlin tool generate-keystore` creates a keystore.
- No product flavours, build config fields, manifest placeholders, instrumented tests or Android
  Lint.
- The video grid needs `READ_MEDIA_VIDEO`, `READ_MEDIA_VISUAL_USER_SELECTED` and
  `READ_EXTERNAL_STORAGE` (to API 32) in `mobile/android/src/AndroidManifest.xml`. They are also its
  switch: without them the app lists nothing and Add a video opens the system picker.
  Google Play asks for a declaration for `READ_MEDIA_VIDEO`.
- Kodio needs the application context before its first player:
  `AndroidAudioSystem.setApplicationContext`, called from `KodioPlatform.android.kt`.

**iOS**

- The entry point is a `@main` struct in a Swift file in `mobile/ios/src/`.
- Usage description strings go in `mobile/ios/src/Info.plist` by hand. This app will need
  `NSPhotoLibraryUsageDescription` for the device grid and `NSPhotoLibraryAddUsageDescription` for
  saving to the gallery. It also carries `NSMicrophoneUsageDescription`, though the app never
  records: Kodio's recording code is linked in with its playback, and App Store Connect refuses a
  binary that names the microphone APIs without the string (ITMS-90683).
- Swift can call Kotlin. Kotlin cannot see Swift declarations. Platform frameworks such as Photos
  and AVFoundation are available to Kotlin directly, so PhotoKit can be used from `src@ios`.
- Swift Package Manager dependencies are supported as of 0.13. CocoaPods is not supported.
- All Kotlin is linked into one framework named `KotlinModules`.
- Only arm64 devices and arm64 simulators. This matches filmstrip.

**Web**

- `./kotlin run -m web` starts a development server. `./kotlin build` produces a static bundle.
- `kit web assemble` links the release Wasm build and writes what the site serves at `/app`
  into `build/web-app`: `web.wasm` without its `name` section, the app's files renamed by
  content hash, the page in `site/app/` with one static import map, `sizes.json` for the loading
  screen and the `/app/*` headers block. `kit dev site` serves `build/web-app` at `/app/`.
  `--site` copies it into `site/dist` after `astro build`, as the site's `deploy` script does.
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
| Compose previews | In the IDE they depend on its plugins. `kit preview app` renders the `@Preview` functions of common code to images, with no device. | `@DevelopmentEntryPoint` with hot reload on desktop is the documented alternative. |
| Code generation hooks | None in YAML. | KSP is supported, but its output is not visible to common code. An `expect` in common code with a generated `actual` per target works (Room). |

## IDE

IntelliJ IDEA 2026.2.3 or later with the "Kotlin Toolchain" plugin. Android Studio support is
mentioned in release notes and its level was not confirmed.

## Continuous integration

A workflow needs no JDK setup step: the wrapper downloads its own runtime and the toolchain
provisions the JDK.

The toolchain is not free of daemons where Android is built. An Android build starts two Gradle
daemons, one with a 4 GB heap, and they outlive the `./kotlin` call that started them. The
repository was private on 2026-11-12, so `ubuntu-latest` was a runner with 2 cores and 8 GB. That day the
`test` job stalled twice in its build step, after the tests had passed: the daemons from the test
step were still up while two wasm links and the Android build ran, the runner stopped answering,
no log was kept, and the job's own time limit could not be enforced. The cause was read from what
the runs left behind and was not measured. `ci.yml` therefore sets `AMPER_NO_GRADLE_DAEMON`, stops
the daemons by name between steps, builds wasmJs in a step of its own, runs each step under
`timeout`, and prints memory and disk into the log every 30 seconds through
`.github/scripts/ci-monitor.sh`. If a step stalls again, read its last `[mon]` line before
cancelling the run.

On 2026-11-26 the `test` job took 32 minutes. The app's jobs in `ci.yml` (`app-lint`,
`app-compile`, `app-compile-ios`, `app-test`) therefore run only when the `changes` job finds one of
the app's files (the `app` target's `paths` in `.kit/kit.config.ts`) in the change, from GitHub's
compare of the two commits (`kit affected app`). A pull request is linted, tested for the JVM and Android, and
built for the JVM, Android and wasmJs. A push to main is linted and built for those and for iOS,
with no tests, since what was merged was tested in its pull request. A break only iOS has
therefore shows on main, after the merge. Renovate's pull requests are built for iOS too, since
they merge with no review.
Every job in `ci.yml` feeds its last job, `gate`, which fails when any of them failed or was
cancelled and passes when they passed or were skipped. `gate` is the one check a ruleset requires,
so a pull request that skips the app's jobs can still merge.
A pull request builds and tests in two jobs side by side, so the JVM and Android code is compiled
in both. The five rendered tests that try every combination of shape, size and order (about 7
of the 11 minutes of JVM tests) render a spread of the combinations, each loop turn a
different one, through `RenderedMedia.sampled`, locally as on CI. A run with
`POCKETVCR_EVERY_COMBINATION` set renders them all.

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
`build/`, and `kit format` (or `kit lint --fix`) rewrites them. The style is `.editorconfig`: 2-space
indent, 120 columns, trailing commas, with ktlint's function-naming rule relaxed for `@Composable`
functions and its property-naming and filename rules off.

ktlint is pinned in `mise.toml`. Install it with `mise install`, or `brew install ktlint` for the
same version. `lefthook.yml` runs `kit lint --staged --fix` before each commit, on the staged Kotlin
files only: `mise install` provides lefthook (pinned in `mise.toml`). Run `lefthook install` once per clone.
`kit doctor` reports a missing ktlint, mise or hook. The `ci` workflow runs `kit lint app`, then the JVM
and Android tests and a JVM, Android and Wasm build, on Linux. On a push to main, or a run started by
hand, it also compiles the app for the iOS simulator on macOS, unsigned.
The site is a second kit target with its own checks and its own CI job: see [The site](#the-site).
The api and its shared package are two more, with one CI job between them: see [The api](#the-api).
`kit lint` checks the syntax of the Maestro flows only where Maestro is installed, and CI does not
install it, so the flows are syntax-checked locally only.

## Releases with kit

[kit](https://github.com/jordond/kit) (`@jordond/kit`, a dev dependency) owns versions and store
releases. Install it globally (`bun add -g @jordond/kit`): in this repo the global `kit` runs the repo's
pinned copy. Then run `kit init` (installs `.kit/`, copies `.env.example` to `.env` and downloads the
toolchain) and `kit doctor`. `kit test kit` and `kit config` also need `bun install --cwd packages/shared`.
Without the global install, run `bun install --cwd .kit` and use `.kit/node_modules/.bin/kit`.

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
bump` also rewrites their copies, `versionName` in `mobile/android/module.yaml` and `MARKETING_VERSION` in
`mobile/ios/Configuration/Config.xcconfig`, in the same commit, and releases fail if they differ. Build
numbers are never committed: each release takes the store's highest plus one.

`kit release android` runs `./kotlin package -m android` with `versionName`, `versionCode` and
signing written into `mobile/android/module.yaml` for that build only, then uploads to Play. `kit release
ios` archives the `app` scheme with match's App Store profile (the Release configuration signs
manually) and uploads to TestFlight or the App Store. Secrets come from `.env` locally, or in the
`distribute` workflow (Actions → distribute → platform, track) from the `release` environment for
internal, alpha and beta and the `production` environment for prod, which holds the required
reviewers. An environment's secret wins over a repository secret of the same name. The names are in
`.env.example`, and `env.githubSecrets` in `.kit/kit.config.ts` places each in its environments:
`kit env push --github` sets them from `.env` (`--dry-run` lists them) and `kit env check` compares. A release also needs its platform's `PVCR_*` build values (`release.buildValues`):
kit stops it before the build when one is missing, and an Xcode archive fails on its own. On CI they come from the
`APP_DOTENV` secret, which kit builds from the release's `PVCR_*` lines of `.env`.

The first upload to each store has no previous build number: pass `--code 1` or `--build 1`. Google
Play also needs the first bundle uploaded by hand before its API accepts one, and while the Play app
is a draft, releases need `--draft`.

## QA and store screenshots with kit

kit also runs the app on a simulator or an emulator with [Maestro](https://maestro.dev) 2.9.0, takes
the store screenshots and pushes the store listing. This was added on 2026-11-12 with kit 0.7.0.
The rules for
writing a flow are in `mobile/maestro/README.md`, and the fixture is described in `mobile/fixtures/README.md`.

| Task | Command |
|---|---|
| List devices | `kit device list` |
| On-device QA | `kit qa ios --device <id>`, `kit qa android --device <id>` |
| The video grid flow, by hand | `kit qa ios --suite qa-picker --device <id>` |
| Raw screenshots | `kit shots ios --device <id>`, `kit shots ipad --device <id>`, `kit shots android --device <id>` |
| Store screenshots from the raw ones | `kit shots export` |
| Check the listing without sending it | `kit release metadata push ios --dry-run`, `kit release metadata push android --dry-run`, with `--only-screenshots` for the images alone |
| Load or capture a fixture | `kit fixture load ios shelf --device <id>`, `kit fixture dump ios shelf --device <id>`, and the same with `mixtape` |
| Put the status bar back | `kit device statusbar ios --clear --device <id>` |

Always pass `--device` with a simulator UDID or an adb serial. Without it kit takes whatever
simulator is running. When nothing is running, kit creates and boots the device named in
`maestro.devices`: `pvcr-iphone`, `pvcr-ipad` and `pvcr_pixel`, the last on a Google Play image.

**Suites.** `maestro.suites` in `.kit/kit.config.ts` defines them all. The table does not list every one.

| Suite | Flows | Fixture | Run by |
|---|---|---|---|
| `qa` | `smoke`, then `empty-shelf` as a second stage | `shelf` | `kit qa` |
| `shots` | `shots` (tag `screenshots`) | `shelf` | `kit shots` |
| `qa-picker` | `add-video` (tag `picker`) | none | `kit qa <target> --suite qa-picker` only |
| `qa-picker-several` | `tape-several` (tag `picker-several`) | none | `kit qa <target> --suite qa-picker-several` only |
| `screens` | `screens` (tag `screens`) | `shelf` | `kit shots <target> --suite screens` only |
| `qa-store` | `store` (tag `store`) | `shelf` | `PVCR_GUEST=1 kit qa <target> --suite qa-store` only |
| `qa-mixtape` | `mixtape` and `mixtape-contents` (tag `mixtape`) | `mixtape` | `kit qa <target> --suite qa-mixtape` only |

`kit qa` and `kit shots` build and install the debug app, load the fixture, then run the flows.
The flows launch the app with the automation switch, so
nothing on screen moves except a playing tape. `qa-picker` adds a clip to the device's gallery and picks it in the app's video grid, so it changes the device and is not
part of `kit qa`. `qa-picker-several` does the same with three copies of the clip.
It reads `mobile/maestro/media/steps.mp4`, which has to be a real copy of the fixture's clip and not a
symbolic link.

**The fixtures.** There are four.

| Fixture | Holds | Loaded by |
|---|---|---|
| `shelf` | A Room database with six tapes of one video each, the settings and membership files, six clips of about 6 MB in total and six label pictures | `qa`, `shots`, `screens`, `qa-store` |
| `full-shelf` | A Room database with 32 tapes in the Shelf view, playing the six clips of `shelf`, which `prepare.ts` copies in at load time, and no label pictures | `shots-shelf` |
| `showcase` | A Room database with six tapes, the first a tape of six videos cut from the clips of `shelf`, which `prepare.ts` copies in at load time, and no label pictures | `shots-mixtape`, `shots-fold-mixtape`, `promo-j-mixtape` |
| `mixtape` | A Room database with one tape of three videos, the third trimmed, the same settings and membership files, three clips and no label picture | `qa-mixtape` |

The `fixtures` block of the config says where each file goes in the app's private storage on each
platform, and it is the same for both. The database stores each video in its
iOS form, and `mobile/fixtures/prepare.ts` rewrites it for Android on a copy at load time. Dump a
fixture from iOS only. On Android the fixture needs a debug build, because kit copies it with
`run-as`.

**Screenshots.** `kit shots <target>` runs three suites with one build (`shots.suites`): `shots` writes six
PNGs to `mobile/maestro/screenshots/<target>/`, `shots-shelf` a seventh, the Shelf view of the
`full-shelf` fixture, and `shots-mixtape` three more, of the tape of six videos in the `showcase` fixture.
`kit shots export` renders the seven pages of `brand/store/` (`shots.slides`) around them in headless
Chrome and writes 21 files:

| Where | Files |
|---|---|
| `mobile/fastlane/screenshots/en-US/` | Seven `iphone-6.9` at 1320 x 2868 and seven `ipad-13` at 2064 x 2752 |
| `mobile/fastlane/metadata/android/en-US/images/phoneScreenshots/` | Seven at 1440 x 2560 |

Only the exported screenshots are committed. The raw ones in `mobile/maestro/screenshots/` are ignored
by git, so run `kit shots <target>` for each of the three targets before `kit shots export`. After a
change to the words or the styles, `kit shots export` alone renders them again. The fonts are the app's
own, read from `mobile/core/composeResources/font/`. `brand/store/store.css` says how one page serves the
three sizes.

**The listing.** `mobile/fastlane/metadata/` holds the App Store text (`en-US/` and the category and
copyright files) and `mobile/fastlane/metadata/android/en-US/` the Google Play text. There is one locale.
`kit release metadata push <ios|android>` sends the text and the screenshots to the store. The App Store
takes them only on a version that is being prepared, and a prod release submits its version at once, so
send the listing with the release: `kit release ios --track prod --notes "…" --listing`. Only
`--dry-run` has been run: iOS listed 12 images and 8 text files, Android 6 images and 3 text files, before the seventh slide,
with no problems. Nothing has been pushed to either store.

**All of the store copy is a placeholder.** The app name, subtitle, headlines on the screenshots,
description, keywords and the brand mark are drafts that the maintainer has not reviewed. There is no
support URL or privacy URL file yet. Do not push the listing until the maintainer has replaced or
approved them.

There is no QA job in CI. The flows are run by hand.

**Tools.** `kit doctor` checks Maestro, a Java runtime for it and Chrome. `mobile/fixtures/prepare.ts`
needs bun, and `mobile/fixtures/build.ts` needs `ffprobe`.

## The site

`site/` is the site for pocketvcr.com: a static landing page and three legal pages,
built with
[Astro](https://astro.build) and served by Cloudflare Workers Static Assets. It is the kit target
`site`. `mobile/web` is the app compiled to Wasm. It is not part of the Astro build, and
`kit web assemble --site` copies it into `site/dist/app`.

`site/` is a bun package of its own, with its own `bun.lock`, as `.kit/` is. Run
`bun install --cwd site` once.

| Task | Command |
|---|---|
| Serve it locally | `kit dev site` |
| Type check the `.astro` files and lint the rest | `kit check site` |
| Format | `kit format site` |
| Build it, then test what was built | `kit test site` |
| Deploy | `kit deploy site` (`--dry-run` prints the command) |
| Favicons | `kit icons` |
| Link preview image | `kit og` |
| Screenshots, as the pull request preview takes them | `bun run screenshots` in `site/`, after a build |

- Two tools share the files by type. Astro builds the site and `astro check` type checks the
  `.astro` files. Vite+ (`vp`) lints, formats and tests the `.ts`, `.mjs`, `.css` and `.json`
  files, with the settings in `site/vite.config.ts`, since oxlint and oxfmt cannot parse `.astro`.
  Astro builds with its own copy of Vite and does not read that file.
- `site/src/site.ts` holds the name, the URL, the title, the description, the store links, the
  two email addresses and the list of legal pages with the date they were last updated. The pages,
  their metadata, the JSON-LD, the footer and `llms.txt` all read it. The store buttons link to
  the two listings. A store whose URL is `null` gets a button that says it is coming soon.
- The legal pages are `privacy.astro`, `terms.astro` and `data-deletion.astro`, each wrapped in
  `components/Legal.astro`, which draws the title, the date, the short version and the numbered
  sections. Change `legal.updated` in `site.ts` whenever their text changes.
- The home page ships one script of its own, bundled by Astro, and the other pages ship none. The
  site loads nothing from another host. The fonts are downloaded from
  Fontsource when the site is built and are served from the site. `site/public/_headers` sets the
  security headers, with a Content-Security-Policy that allows the site itself and nothing else.
- `site/test/build.test.ts` reads `site/dist` after a build: one `<h1>`, the canonical URL, the
  Open Graph image, JSON-LD that parses, one bundled script under 12 KB gzipped on the
  home page and none on the help and legal pages, a sitemap with the home page and the legal pages, each legal
  page's heading, date and links, `robots.txt`,
  `llms.txt`, and every icon the page and the manifest name.
- `kit icons` writes the files in `site/public` that are icons (`brand/README.md`). `kit og`
  renders `brand/og.html` to `site/public/og.png` with headless Chrome, through the `og` page in
  `shots.pages`, and needs Chrome and `magick`. Both outputs are committed, so a build needs
  neither tool. A second run of either leaves no diff.
- The `site` job in `ci.yml` installs the site's packages and runs `kit check site` and
  `kit test site`. CI never deploys to pocketvcr.com.
- The `site visual` job in `ci.yml` compares each page with its baseline (below). It reads no
  secret, so a fork's pull request runs it too.

### Visual baselines

`site/test/visual/` holds a Playwright test per page (`site/test/visual/pages.ts` lists them), at
the desktop and phone sizes the design was drawn at, with reduced motion so every stage and the
deck sit on their rest frame. Each render is compared with its baseline in
`site/test/visual/__screenshots__/`, allowing 500 pixels of difference for antialiasing. Only
Linux renders from CI are committed: a local run on macOS writes `*-darwin.png` files beside them,
which git ignores, and compares against those from then on.

On a mismatch the job uploads the new renders as `visual-baselines` and the diffs as
`visual-report`, then fails, and `gate` with it. `visual-comment.yml` runs when `ci` finishes on a
pull request, from main's copy, and keeps one comment up to date with the result and links to
the artifacts. On a branch of this repository the comment has an accept box: ticking it runs
`visual-accept.yml`, which checks that whoever ticked it has write access and that the branch has
not moved, and commits the baselines to the branch. A fork's pull request gets the links
and no box: its author commits the baselines from the artifact.

`visual-accept.yml`, `licence-comment.yml` and `licence-accept.yml` push as a GitHub App
(`.github/scripts/app-push.sh`), not with the workflow's own token: ci for a push by that token waits
for an approval, and `gate` from a run started by hand does not count for a pull request. The App has
Contents read and write and is installed on this repository alone. Its id and private key are
`CI_APP_ID` and `CI_APP_PRIVATE_KEY_BASE64` in the `ci-commit` environment, which
`kit env push --github` sets from `.env`.

`bun run test:visual` in `site/`, after `kit build site`, runs the comparison locally;
`bun run test:visual:update` writes new local baselines.

### Previews on pull requests

`.github/workflows/site-preview.yml` runs on a pull request that changes a file under `site/`, and
on no other. It builds the site, takes a desktop and a phone screenshot of the home page, the
404 page and the legal pages with Playwright (`site/scripts/preview.ts`), uploads the build as a Worker version with
the preview alias `pr-<number>`, and keeps one comment on the pull request up to date with the
preview's URL and the screenshots. The screenshots are written into `dist/__screenshots__/`
before the upload, so the preview serves them and the comment links to them. They are a picture
to look at: the `site visual` job in `ci.yml` is the one that compares.

A preview takes no traffic from pocketvcr.com. `wrangler versions upload` adds a version and only
`wrangler deploy` changes what the domain serves. `site/public/_headers` marks every `workers.dev`
host `noindex`.

The job runs in the `preview` environment, which holds its two secrets: `CLOUDFLARE_API_TOKEN`, a
token of its own with Workers Scripts edit only (not the one that deploys; `kit env push --github` sends
`PREVIEW_CLOUDFLARE_API_TOKEN` from `.env` under that name), and `CLOUDFLARE_ACCOUNT_ID`. It also needs a `workers.dev` subdomain on the account. It does not
need the pocketvcr.com zone. Not confirmed: whether the first upload creates the Worker
`pocketvcr-site` when it does not exist yet. If the first run fails on that, run
`kit deploy site` once, which needs the zone, or remove `routes` for that one deploy. A pull
request from a fork gets no preview, because it has no secrets: its screenshots are the `site
visual` job's `site-screenshots` artifact, which the visual comment links.

`bun run screenshots` in `site/`, after a build, takes the same screenshots locally
(`bunx playwright install chromium` once).

### Deploying

`site/wrangler.jsonc` names the Worker `pocketvcr-site` and the custom domains `pocketvcr.com` and
`www.pocketvcr.com`. Before the first deploy, pocketvcr.com must be a zone on the Cloudflare
account, and `wrangler login` (or `CLOUDFLARE_API_TOKEN`) must be done, with
`CLOUDFLARE_ACCOUNT_ID` in `.env`: no `wrangler.jsonc` names the account. Add a redirect rule from
`www` to the apex in the dashboard.
There is no staging environment. kit's `--preview`, `kit open` and `kit logs` are for `worker`
targets and do not apply.

After a deploy, check:

- the headers, with `curl -I https://pocketvcr.com`
- that `/robots.txt`, `/sitemap-index.xml`, `/llms.txt`, `/favicon.ico` and `/og.png` return 200
- that an unknown path returns the 404 page with status 404
- the link preview in iMessage and Slack

## The api

`api/` is a Cloudflare Worker for `api.pocketvcr.com`, the kit target `api`, and
`packages/shared/` is the code it shares, the kit target `shared`. Both are bun packages of their
own like `site/`. There is no root `package.json` and so no bun workspace (see [Files](#files)).
Run `bun install --cwd packages/shared` and then `bun install --cwd api` once. `kit dev api` serves
it locally, `kit check api shared` and `kit test api shared` lint and test both, and the `api` job
in `ci.yml` runs those two and `kit build api`. It is in production, and no
workflow deploys it: `kit deploy api` is for the maintainers only (see [AGENTS.md](../AGENTS.md)).

## If the toolchain blocks the project

There is no Gradle interop in this version. The fallback is to migrate to Gradle. The source
layout maps directly (`src` to `commonMain`, `src@android` to `androidMain`, and so on).
