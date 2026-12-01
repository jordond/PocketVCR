<div align="center">

<img src="brand/creative/hero-1920x1280.png" alt="Three phones showing PocketVCR: the tape shelf, a tape playing in the deck, and the picture settings" width="100%">

# PocketVCR

**Turn the videos on your phone into VHS tapes.**

<a href="https://apps.apple.com/app/id6838862859"><img src="https://developer.apple.com/assets/elements/badges/download-on-the-app-store.svg" alt="Download on the App Store" width="144" height="48"></a>
<a href="https://play.google.com/store/apps/details?id=com.pocketvcr"><img src="https://upload.wikimedia.org/wikipedia/commons/7/78/Google_Play_Store_badge_EN.svg" alt="Get it on Google Play" width="162" height="48"></a>

[![Version](https://img.shields.io/badge/dynamic/toml?url=https%3A%2F%2Fraw.githubusercontent.com%2Fjordond%2FPocketVCR%2Fmain%2Flibs.versions.toml&query=%24.versions%5B%27app-android-version%27%5D&label=version&prefix=v&color=d6006c)](libs.versions.toml)
[![Kotlin](https://img.shields.io/badge/dynamic/yaml?url=https%3A%2F%2Fraw.githubusercontent.com%2Fjordond%2FPocketVCR%2Fmain%2Ftemplates%2Fcommon.module-template.yaml&query=%24.settings.kotlin.version&label=Kotlin&logo=kotlin&logoColor=white&color=7F52FF)](https://kotlinlang.org)
[![Compose Multiplatform](https://img.shields.io/badge/dynamic/yaml?url=https%3A%2F%2Fraw.githubusercontent.com%2Fjordond%2FPocketVCR%2Fmain%2Ftemplates%2Fcommon.module-template.yaml&query=%24.settings.compose.version&label=Compose%20Multiplatform&logo=jetpackcompose&logoColor=white&color=4285F4)](https://www.jetbrains.com/compose-multiplatform/)
[![Platforms](https://img.shields.io/badge/platforms-Android%20%7C%20iOS%20%7C%20web-1e1b3a)](#run-it)

[![CI](https://github.com/jordond/PocketVCR/actions/workflows/ci.yml/badge.svg)](https://github.com/jordond/PocketVCR/actions/workflows/ci.yml)
[![OpenSSF Scorecard](https://api.scorecard.dev/projects/github.com/jordond/PocketVCR/badge)](https://scorecard.dev/viewer/?uri=github.com/jordond/PocketVCR)
[![Licence](https://img.shields.io/badge/licence-GPL--3.0--or--later-blue)](LICENSE)
[![PRs welcome](https://img.shields.io/badge/PRs-welcome-2ec4b6)](CONTRIBUTING.md)

[Web app](https://pocketvcr.com/app) · [Website](https://pocketvcr.com) · [Docs](docs/build.md) · [Contributing](CONTRIBUTING.md)

</div>

Pick one or more videos and PocketVCR puts them on a tape: one cassette with a name, a sleeve, a frame and a
look.

## Features

- Tapes stand on a shelf, each with its name, date and sleeve.
- The deck plays, pauses, rewinds, fast forwards and ejects a tape, with the noise, tracking and sounds of a
  real VCR.
- A tape's picture has a format (VHS, Betamax, Hi8, CCTV or Broadcast) and a shape (4:3, 16:9, 1:1 or 9:16).
- A tape exports as a video file with the look burned in.
- Videos stay on the device: there is no account and no upload.
- The app is free. The in-app store sells the membership card, packs (decks, formats, sleeve styles, sound
  sets) and Own the Store as one-time purchases.

## Run it

Use it in a browser at [pocketvcr.com/app](https://pocketvcr.com/app), or build it:

```sh
git clone https://github.com/jordond/PocketVCR.git && cd PocketVCR
mise install
bun add -g @jordond/kit
kit init
kit dev app      # the desktop app, with hot reload
```

That needs no accounts and talks to no server of ours. [Before you start](#before-you-start) has the full
setup, and [What runs without accounts](#what-runs-without-accounts) says what needs your own.

## Built with

| Part | Stack |
| --- | --- |
| App | [Kotlin Multiplatform](https://kotlinlang.org/multiplatform/) and [Compose Multiplatform](https://www.jetbrains.com/compose-multiplatform/), built with the [Kotlin Toolchain](https://kotlin-toolchain.org/latest/). Navigation 3, Room, Metro, and [filmstrip](https://github.com/jordond/filmstrip) for the video effects and export. |
| api | A [Cloudflare Worker](https://developers.cloudflare.com/workers/) with Hono, zod and D1. |
| Dashboard | A Vite and React single-page app on a Worker of its own. |
| Site | [Astro](https://astro.build). |
| Tooling | [kit](https://github.com/jordond/kit) runs the builds, tests, lint and releases. |

## What is in this repo

| Path | What it is |
| --- | --- |
| `mobile/core/` | The whole app: every screen, rule and platform adapter, in one Kotlin Multiplatform module with Compose Multiplatform UI. |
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
bun add -g @jordond/kit   # kit on your PATH; in this repo it runs the repo's pinned copy
kit init                  # installs .kit/, copies .env.example to .env and downloads the toolchain
kit doctor                # reports anything missing
lefthook install          # runs kit lint on staged Kotlin files before each commit
```

Without the global install, run `bun install --cwd .kit` and use `./.kit/node_modules/.bin/kit` in place of `kit`.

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

## Running your own

A published fork needs its own name and icons ([TRADEMARKS.md](TRADEMARKS.md)), its own application ids
(`applicationId` in `mobile/android/module.yaml`, the bundle id in `mobile/ios`), its own store listings, and its
own server, RevenueCat and Sentry projects in its `PVCR_*` values. Never point a fork at `api.pocketvcr.com`.

## Contributing

Read [CONTRIBUTING.md](CONTRIBUTING.md) first. Report a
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
