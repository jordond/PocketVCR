# Contributing

Thanks for helping with PocketVCR. This file says how to get a change merged. The README covers setting up a
clone; [docs/](docs/README.md) is the reference for how the app is built.

## Before you write code

Open an issue first for anything bigger than a small fix, so we can agree on the shape before you spend time
on it. Security problems go to a private report ([SECURITY.md](SECURITY.md)), never an issue.

## Sign-off (DCO)

Every commit needs a `Signed-off-by:` line, which certifies the
[Developer Certificate of Origin](https://developercertificate.org): that you wrote the change, or have the right
to submit it, under this repository's licence. `git commit -s` adds it. A pull request with an unsigned commit
cannot merge; `git rebase --signoff main` signs every commit on a branch.

## Licence of contributions

Contributions are licensed GPL-3.0-or-later plus the section 7 additional permission at the top of
[LICENSE](LICENSE) (app stores, and linking with Google Play's libraries). There is no CLA: you keep the copyright
in what you write. Don't add artwork, fonts, sounds or code under another licence without saying so in the pull
request; each needs a line in [REUSE.toml](REUSE.toml) and, if it ships, [NOTICE](NOTICE). The PocketVCR name
and `brand/` are not open for reuse ([TRADEMARKS.md](TRADEMARKS.md)).

## The rules a change follows

- [docs/conventions.md](docs/conventions.md) is the list of hard rules for the app's code: types, layers,
  injection, comments, UI tiers, screens and their Models, coroutines, tests, naming. Review holds them.
- [docs/architecture.md](docs/architecture.md) is the package tree and who may import whom, and
  [docs/glossary.md](docs/glossary.md) the house words (tape, deck, shelf, sleeve, standing).
- [AGENTS.md](AGENTS.md) has the rules for the api, the dashboard and the contract. The ones that catch people
  out:
  - A change to what the app is sent changes three places: the zod schema in `packages/shared`, the Kotlin model in
    `mobile/core/src/com/pocketvcr/core/model/config/`, and a fixture in `contract/remote-config/`. A new field is
    optional with a default on both sides. `kit config fixtures` regenerates the generated files.
  - A usage count changes three places too: `packages/shared/src/analytics-events.ts`, the Kotlin
    `AnalyticsEvent`, and `contract/analytics/events.json`. Every property is an enum, a flag, a bucket or a small
    count: never a name, a label's text, a path or an exact number.
  - `remote_config` and `admin_audit` are append-only, and there is no `package.json` at the repo root.
- Comments only where the code cannot say it; rename instead of explaining a name.

## Checking a change

Use `kit`, never `./kotlin` directly. Before you push:

```sh
kit check                                            # lint and typecheck everything (kit check --fix fixes)
kit test app -p jvm                                  # the app's JVM tests
kit test app -p android                              # when you changed src@android
kit test app -p iosSimulatorArm64                    # when you changed src@ios (macOS only)
kit test api shared admin                            # when you changed the api, the dashboard or the contract
kit test site                                        # when you changed the site
```

Don't run the `wasmJs` tests: the toolchain's test page lacks the import map the web app needs. `kit build app -p
wasmJs` is enough. The rendered-video tests need `ffmpeg` 8.0 or later on the `PATH`.

A UI change wants a screenshot or a short recording in the pull request. A site change that moves a page fails
the visual comparison until the new baselines are accepted (the pull request's visual comment explains how).

## Pull requests

- One topic per pull request, with a title that says what changes ("Fix the deck's eject on a part change"), not
  how.
- Keep the branch up to date by rebasing on `main`.
- CI runs on every pull request; a fork's first run waits for a maintainer's approval.
- Don't bump dependencies by hand: Renovate does, on a schedule.
