# PocketVCR

This project is targeting Android, iOS, Desktop (JVM), Web (Wasm), built with
the [Kotlin Toolchain](https://kotlin-toolchain.org/latest/).

- [/mobile/android](./mobile/android) contains the Android application.
- [/mobile/desktop](./mobile/desktop) contains the desktop (JVM) application.
- [/mobile/ios](./mobile/ios) contains the iOS application.
- [/mobile/core](./mobile/core) holds the code shared across your applications — Compose UI,
  business logic, and platform-specific implementations. [src](./mobile/core/src) is for common code; the
  sibling `src@<platform>` folders (for example `src@android`) hold code compiled only for the platform named in the
  folder.
- [/mobile/web](./mobile/web) contains the web application, compiled to WebAssembly with Kotlin/Wasm.
- [/site](./site) is the landing page for pocketvcr.com, built with Astro. It is not the web application.

The `kotlin` (macOS/Linux) and `kotlin.bat` (Windows) scripts in the project root are self-bootstrapping wrappers for
the Kotlin Toolchain: they download the pinned toolchain version on first use, so no separate installation is required.
Build the whole project with `./kotlin build`.

### Running

Run each module from the command line:

- Android app: `./kotlin run -m android`
- Desktop app: `./kotlin run -m desktop`
- iOS app: `./kotlin run -m ios`
- Web app: `./kotlin run -m web`

### Testing

Run the project's tests with `./kotlin test`, or `./kotlin test -m <module>` for a single module.

### Releases

Versions and store releases go through [kit](https://github.com/jordond/kit): `bun install --cwd .kit`, `kit init`,
then `kit release android|ios --track internal`. See [docs/build.md](docs/build.md#releases-with-kit).

kit also runs the app on a simulator or an emulator (`kit qa ios|android`) and makes the store screenshots
(`kit shots ios|ipad|android`, then `kit shots export`). See
[docs/build.md](docs/build.md#qa-and-store-screenshots-with-kit).

### The site

`bun install --cwd site` once, then `kit dev site` serves the landing page and `kit deploy site` puts it on
Cloudflare. `kit icons` writes its favicons and `kit og` its link preview image. See
[docs/build.md](docs/build.md#the-site).

---

Learn more
about [Kotlin Multiplatform](https://www.jetbrains.com/help/kotlin-multiplatform-dev/get-started.html), [Kotlin Toolchain](https://kotlin-toolchain.org/latest/), [Compose Multiplatform](https://kotlinlang.org/compose-multiplatform/), [Kotlin/Wasm](https://kotl.in/wasm/), [Ktor](https://ktor.io/).
