# Licences plugin

A local Kotlin Toolchain plugin (`product: jvm/amper-plugin`) that builds the open-source licence list shown
in the app. It is enabled on `shared` (`plugins: { licences: enabled }`) and registered in `project.yaml`.
It is a build tool only: nothing from this module is in the app binaries.

## Regenerate

```
./kotlin do licences
```

This asks the toolchain for the resolved dependency graph of each platform, reads the POM of every artifact in
it (and its parent POMs when the licence is inherited), groups the per-target artifacts of one library, normalises the
licence names to SPDX ids, merges `overrides.json`, and writes into `mobile/core/composeResources/files/licences/`:

- `libraries.json`, sorted by name, with no timestamps. The format is read by the app.
- `texts/`, the licence text of every library in the list.

Run it twice and the second run changes nothing. Review the diff and commit it with the change that caused it.
It works offline once the dependencies are resolved: the texts come from `tools/licences/texts/`.

## Platforms

A plugin task only gets the JVM classpath of its module, and the toolchain cannot resolve the Android, iOS or web
dependencies of another module into a task input. So the plugin runs `./kotlin show dependencies` itself, once per
platform, and parses the tree it prints (`Resolution.kt`):

| `platforms` value | Modules | Platform | Scope |
|---|---|---|---|
| `android` | `android`, `core` | `android` | runtime |
| `ios` | `ios`, `core` | `iosArm64` | compile (native has no runtime graph) |
| `desktop` | `desktop`, `core` | `jvm` | runtime |
| `web` | `web`, `core` | `wasmJs` | runtime |

Constraints (`(c)`) and the empty `9999.0-empty` artifact are skipped. Each entry in `libraries.json` has
`"platforms": [...]` with the platforms it ships on. The field is left out when a library ships on all four. The app
treats a missing field as all four.

## The check

```
./kotlin check licencesFresh
```

CI runs it before the tests. It builds the same result in memory and fails, naming the libraries and files that differ, when:

- `libraries.json` or a file in `texts/` differs from what the generator would write
- a library has neither a licence in its POM nor an entry in `overrides.json`
- a POM names a licence `Spdx.kt` does not know, including an LGPL with no version or a version `Spdx.kt` has no row for
- a library in `libs.versions.toml` is neither resolved on any platform nor covered by an override
- an override is on no platform (no resolved artifact and no `platforms`), or lists `platforms` for a library the
  graph already places
- an override pins a `version` that differs from the resolved one.

It is never skipped by execution avoidance.

On a pull request, ci regenerates a stale list for the branch and uploads it. When only versions moved and Renovate opened the pull
request, `licence-comment.yml` commits the list to the branch and starts ci again. For any other change (a new library,
another licence, a new text) it posts a comment that shows the change, with a box: tick it to commit the list. A list
the generator cannot build (the last five cases above) still needs a fix by hand.

## What the resolved graphs do not see

- Native code inside a library that its POM does not describe: the SQLite in `sqlite-bundled`, and what Skiko links
  (Skia, HarfBuzz, ICU, libpng, libjpeg-turbo, libwebp, zlib, Expat, FreeType, piex, Wuffs, Brotli).
- npm packages the web build bundles (`mediabunny`, `@js-joda/core`). They are in the toolchain's build output, not in
  a Maven graph.

List these in `overrides.json` with `platforms` and a `source`. Their versions are left out because nothing could
tell when they go stale. The lists were taken from the Skiko build file and the web build's `vendors` folder: when
Skiko or a web dependency is updated, check them again.

## Add an override

An entry in `overrides.json` under `libraries`:

| Field | Meaning |
|---|---|
| `id` | Lowercase letters, digits and dashes. Stable. An existing generated id is amended, a new one is added. |
| `name`, `version`, `url` | Shown in the list. A new entry needs `name` and `licence`. Do not give a `version` for a resolved library: it comes from the graph, and a pin that differs fails the check. |
| `licence` | An SPDX id from `Spdx.kt` (add a row there, with its text in `texts/`, for a new one). |
| `text` | A file in `texts/` to use as is, for a text that carries its own copyright line (the fonts). |
| `copyright` | The holder for MIT, BSD and OFL texts when the POM names none. |
| `coordinates` | The Maven modules the entry stands for. Resolved artifacts that match join the entry, and give it its version and platforms. |
| `platforms` | `android`, `ios`, `desktop`, `web`. For an entry with no resolved artifact, and required there. |
| `notice` | A line put above the licence text, such as the copyright line of a font under Apache-2.0. |
| `source` | Where the fact came from (a URL, or a file). So the fact can be checked later. Every entry the graph cannot confirm has one. |
| `note` | Why the entry is as it is. |

`notShipped` lists catalogue libraries that are not in the app (test dependencies, build-time processors) with a reason.

For MIT, BSD and OFL a text is written per library, `mit-<id>.txt`, by putting the holder into the
`<copyright holders>` marker of the template in `texts/`. The holder is the override, then the POM organisation, then
the POM developers, then "The <name> authors".

Libraries that share one product (all `org.jetbrains.compose.*`, all `androidx.room3`) are grouped by the table in
`src/Grouping.kt`. A group that mixes licences fails until it is split or given a licence.

## Choosing between licences

A dual-licensed artifact is listed under one licence. The rule is in `SpdxLicences.choose`: the licence with the lowest
`Obligation` wins (anything permissive beats a weak-copyleft licence), and the order of the list in `Spdx.kt` breaks
a tie. When neither is permissive, give the choice in an override, with a `source` and a `note` (Logback is EPL 2.0 or
LGPL 2.1, and the list shows LGPL 2.1).

Google's Play libraries (Play services, the Play Billing Library) are not open source. Their POMs name the Android
Software Development Kit License, which has the row `LicenseRef-Android-SDK` and the text `android-sdk.txt`, taken from
https://developer.android.com/studio/terms. Play Core (in-app review) names its own terms, which have the row
`LicenseRef-Play-Core-SDK` and the text `play-core-sdk.txt`, taken from the `LICENSE` its AAR ships. They are listed so
the list covers everything the Android app ships.

An LGPL is matched by its version: `LGPL-2.1-only`, `LGPL-2.1-or-later` and `LGPL-2.0-or-later` have rows. An LGPL
with no version in its POM (JLayer) or with a version that has no row (3.0) is a problem until an override decides it.
