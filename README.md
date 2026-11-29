# PocketVCR

[![ci](https://github.com/jordond/PocketVCR/actions/workflows/ci.yml/badge.svg)](https://github.com/jordond/PocketVCR/actions/workflows/ci.yml)
[![Licence: GPL-3.0-or-later](https://img.shields.io/badge/licence-GPL--3.0--or--later-blue)](LICENSE)
[![OpenSSF Scorecard](https://api.scorecard.dev/projects/github.com/jordond/PocketVCR/badge)](https://scorecard.dev/viewer/?uri=github.com/jordond/PocketVCR)
![Platforms: Android, iOS, web](https://img.shields.io/badge/platforms-Android%20%7C%20iOS%20%7C%20web-lightgrey)

PocketVCR turns the videos on a phone into VHS tapes. Pick one or more videos and the app puts them on a
tape: one cassette with a name, a sleeve, a frame and a look. The tape stands on the shelf, plays in the deck
with the noise, tracking and sounds of a real VCR, and exports as a video file with the look burned in. The app
is free; the in-app store sells the membership card, packs (decks, formats, sleeve styles, sound sets) and
Own the Store as one-time purchases. Videos stay on the device: there is no account and no upload.

It runs on Android and iOS, and as a web app at [pocketvcr.com/app](https://pocketvcr.com/app).

## What is in this repo

| Path | What it is |
| --- | --- |
| `mobile/core/` | The whole app: every screen, rule and platform adapter, in one Kotlin Multiplatform module with Compose Multiplatform UI. |
| `mobile/android/`, `mobile/ios/`, `mobile/web/`, `mobile/desktop/` | Shells that start the app on each platform. The desktop app is for development only and is not shipped. |
| `api/` | The Cloudflare Worker behind `api.pocketvcr.com`: the app's remote config and its usage counts. |
| `admin/` | The dashboard that edits the remote config: a Vite single-page app on a Worker of its own, behind Cloudflare Access. |
| `packages/shared/` | The TypeScript code `api/` and `admin/` share: the zod schemas of what the app is sent. |
| `contract/` | The fixtures both the api and the app must read: the remote config, the stored config, the usage counts, the pack catalog and the store products. |
| `site/` | The site at pocketvcr.com: a static Astro landing page and the legal pages. It is not the web app. |
| `tools/licences/` | A build plugin that writes the open-source licence list the app shows in Settings. |
| `brand/` | The mark, app icons, store screenshots and link preview image. See [Name and brand](#name-and-brand). |
| `.kit/` | The repo's [kit](https://github.com/jordond/kit) config and its own commands. |

The app is built with the [Kotlin Toolchain](https://kotlin-toolchain.org/latest/) (formerly Amper), not Gradle.
The `kotlin` and `kotlin.bat` wrappers download the pinned toolchain, its JDK and the Android SDK on first use.

## Before you start

- [mise](https://mise.jdx.dev): `mise install` sets up the pinned bun, ktlint and lefthook (`mise.toml`).
- macOS with Xcode 26 or later, for the iOS app (it links iOS 26 APIs).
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

`bun add -g @jordond/kit` lets you type `kit` instead; it runs this repo's pinned copy.

Build, test and lint through `kit`, not `./kotlin` directly: kit runs each tool in the right directory with this
repo's config. `kit --help` lists every command.

## The app

| Task | Command |
| --- | --- |
| Desktop app with hot reload | `kit dev app` |
| Android, iOS or web app | `kit kotlin run -m android`, `kit kotlin run -m ios`, `kit kotlin run -m web` |
| Build | `kit build app` |
| Build one module for one platform | `kit build -m core -p jvm` |
| Test | `kit test app -p jvm -p android -p iosSimulatorArm64` |
| Lint and typecheck | `kit check app` (`kit check --fix` applies the fixes) |
| Only what a branch changed | `kit check --affected`, `kit test --affected` |
| Regenerate the licence list | `kit kotlin do licences` |

The test command leaves out `wasmJs`, as CI does: the toolchain's own test page lacks the import map the web app
needs, so CI only builds the web app.

## The api and the dashboard

`api/`, `admin/`, `packages/shared/` and `site/` are bun packages of their own. There is no `package.json` at the
repo root: one there breaks the Kotlin toolchain's Wasm test setup.

```sh
bun install --cwd packages/shared && bun install --cwd api && bun install --cwd admin
kit db migrate        # local D1 tables, once per fresh checkout
kit env sync          # writes api/.dev.vars and admin/.dev.vars from .env (set INTERNAL_API_SECRET first)
kit dev api           # http://localhost:8787
kit dev admin         # http://localhost:5173, in a second terminal
```

`kit check api shared admin` and `kit test api shared admin` lint and test the three. `kit build api` and
`kit build admin` bundle without deploying. Locally the dashboard admits every request as a dev user; nothing
here reaches Cloudflare. [docs/api.md](docs/api.md) and [docs/admin.md](docs/admin.md) cover the routes, the
config document and the setup.

## The site

```sh
bun install --cwd site
kit dev site          # serves the site, and the web app at /app once `kit web assemble` has run
kit check site
kit test site         # builds the site, then tests what was built
```

## What runs without accounts

A build reads its server address, crash-report DSN and store keys from `PVCR_*` values in `.env`
([tools/buildconfig/README.md](tools/buildconfig/README.md)). Left blank, as `.env.example` has them, the app
talks to nothing of ours: no remote config, no usage counts, no crash reports, and a store that sells nothing.

| Part | Without your own accounts |
| --- | --- |
| App: build, run in an emulator, the simulator or the desktop shell, tests | Yes. |
| App: run on your own iPhone | Needs your own Apple team in `mobile/ios/Configuration/Config.xcconfig`. |
| App: remote config and usage counts | Needs an api: run `kit dev api` and enter its address under Server in a debug build's Internal settings, or deploy your own. |
| App: purchases | Needs RevenueCat and store accounts. |
| App: crash reports | Needs a Sentry project. |
| api, dashboard, site: local dev and tests | Yes, all local. |
| Deploying the api, dashboard or site | Needs a Cloudflare account. |
| Store releases (`kit release`) | Needs App Store Connect and Google Play accounts, signing keys and a Sentry token. The keys are listed in `.env.example`. |

## Running your own

A published fork needs its own name and icons ([TRADEMARKS.md](TRADEMARKS.md)), its own application ids
(`applicationId` in `mobile/android/module.yaml`, the bundle id in `mobile/ios`), its own store listings, and its
own server, RevenueCat and Sentry projects in its `PVCR_*` values. Never point a fork at `api.pocketvcr.com`.

## Docs

[docs/](docs/README.md) is the reference:

- [architecture.md](docs/architecture.md): the modules, the package tree, the layers and who may import whom.
- [conventions.md](docs/conventions.md): the rules every change follows.
- [glossary.md](docs/glossary.md): the house terms (tape, part, deck, shelf, sleeve, store, standing) and the
  types that carry them.
- [specs/](docs/specs/README.md): how the app behaves, topic by topic.
- [build.md](docs/build.md): building, testing and releasing with kit and the Kotlin Toolchain.
- [design-system.md](docs/design-system.md), [sounds.md](docs/sounds.md): the UI's colours, type and
  components, and where the deck sounds come from.
- [api.md](docs/api.md), [api-deploy.md](docs/api-deploy.md), [admin.md](docs/admin.md): the Worker, its
  deploy and the dashboard.

## Contributing

Read [CONTRIBUTING.md](CONTRIBUTING.md) first. Every commit needs a DCO sign-off (`git commit -s`). Report a
security problem privately, as [SECURITY.md](SECURITY.md) says, not in an issue. Everyone here follows the
[code of conduct](CODE_OF_CONDUCT.md).

## Licence

PocketVCR is free software under the [GNU General Public License v3.0 or later](LICENSE), with an additional
permission under section 7 for distribution through app stores and for linking with Google Play's libraries.
[LICENSE](LICENSE) has the full text and the permission. Some files are under other licences (fonts, sounds,
brand artwork): [REUSE.toml](REUSE.toml) says which, and [NOTICE](NOTICE) lists the third-party files.
The libraries the app ships with, and their licences, are listed in the app under Settings, Licences.

## Name and brand

The PocketVCR name, the mark and the files in `brand/` are not covered by the GPL. A fork must use its own name
and icon. [TRADEMARKS.md](TRADEMARKS.md) has the details.
