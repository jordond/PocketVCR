# PocketVCR

PocketVCR turns the videos on your phone into VHS tapes and plays them on an on-screen VCR. It is a Compose
Multiplatform app for Android and iOS, and a web app at [pocketvcr.com/app](https://pocketvcr.com/app), built with
the [Kotlin Toolchain](https://kotlin-toolchain.org/latest/).

- [/mobile/android](./mobile/android), [/mobile/ios](./mobile/ios) and [/mobile/web](./mobile/web) start the app on
  each platform. The web app is compiled to WebAssembly with Kotlin/Wasm. [/mobile/desktop](./mobile/desktop) is a
  desktop (JVM) shell for development only and is not shipped.
- [/mobile/core](./mobile/core) is the code they share: the Compose UI, the domain and data layers, and the
  platform implementations. [src](./mobile/core/src) is common code, and each `src@<platform>` folder (for example
  `src@android`) is compiled only for the platform it names.
- [/api](./api) is the Cloudflare Worker behind the app's remote config and usage counts, and [/admin](./admin) is
  the dashboard that edits the config. [/packages/shared](./packages/shared) is the code the two share, and
  [/contract](./contract) holds the fixtures both the api and the app read.
- [/site](./site) is the landing page for pocketvcr.com, built with Astro. It is not the web app.
- [/docs](./docs/README.md) describes the architecture, the conventions, the design system and the specs.

## Before you start

- [mise](https://mise.jdx.dev): `mise install` sets up the pinned bun, ktlint and lefthook (`mise.toml`).
- macOS with Xcode 16 or later, for the iOS app.
- `ffmpeg` and `ffprobe` 8.0 or later on the `PATH`, for the desktop app only.
- [Maestro](https://maestro.dev) 2.9.0, only for `kit qa` and `kit shots`.

Then, once per clone:

```sh
mise install
bun install --cwd .kit
./.kit/node_modules/.bin/kit init     # copies .env.example to .env and downloads the toolchain
./.kit/node_modules/.bin/kit doctor   # reports anything missing
lefthook install                      # runs kit lint on staged Kotlin files before each commit
```

`bun add -g @jordond/kit` lets you type `kit` instead, and it runs this repo's pinned copy. Build, test and lint
through `kit`, not `./kotlin` directly: kit runs each tool in the right directory with this repo's config.
`kit --help` lists every command, and [AGENTS.md](AGENTS.md) has the short table.

## The app

| Task | Command |
| --- | --- |
| Desktop app with hot reload | `kit dev app` |
| Android, iOS or web app | `kit kotlin run -m android`, `kit kotlin run -m ios`, `kit kotlin run -m web` |
| Build | `kit build app` |
| Test | `kit test app -p jvm -p android -p iosSimulatorArm64` |
| Lint and typecheck | `kit check app` (`kit check --fix` applies the fixes) |

kit also runs the app on a simulator or an emulator (`kit qa ios|android`) and makes the store screenshots
(`kit shots ios|ipad|android`, then `kit shots export`). See
[docs/build.md](docs/build.md#qa-and-store-screenshots-with-kit).

## The api, the dashboard and the site

`api/`, `admin/`, `packages/shared/` and `site/` are bun packages of their own, and `kit dev api`, `kit dev admin`
and `kit dev site` serve them locally. [docs/api.md](docs/api.md), [docs/admin.md](docs/admin.md) and
[docs/build.md](docs/build.md#the-site) cover the setup.

## What runs without accounts

| Part | Without your own accounts |
| --- | --- |
| App tests, and the api, dashboard and site in local dev and tests | Yes, all local. |
| App: run on your own iPhone | Needs your own Apple team as `DEVELOPMENT_TEAM` in `mobile/ios/Configuration/Config.xcconfig`. |
| App: purchases | Needs RevenueCat and store accounts, and their keys as `PVCR_REVENUECAT_*`. |
| App: crash reports | Needs a Sentry project, and its DSN as `PVCR_SENTRY_DSN`. |
| App: display config and usage counts | Needs the api running somewhere, and its address as `PVCR_API_URL`. |
| Deploying the api, dashboard or site | Needs a Cloudflare account. |
| Store releases (`kit release`) | Needs App Store Connect and Google Play accounts, signing keys and a Sentry token. The keys are listed in `.env.example`. |

A build you make yourself talks to none of our services. The api address, the Sentry DSN and the RevenueCat keys
are read from the `PVCR_*` environment variables at build time (`tools/buildconfig/README.md`), and the repo holds
none of them: blank, the app keeps its built-in config, counts nothing, reports no crash and sells nothing. `kit`
reads them from `.env` (`.env.example` lists them). A debug build can still be pointed at an api in Internal
settings.

## Further reading

[Kotlin Multiplatform](https://www.jetbrains.com/help/kotlin-multiplatform-dev/get-started.html),
[Kotlin Toolchain](https://kotlin-toolchain.org/latest/),
[Compose Multiplatform](https://kotlinlang.org/compose-multiplatform/), [Kotlin/Wasm](https://kotl.in/wasm/) and
[Ktor](https://ktor.io/).
