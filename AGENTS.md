<!-- kit:start -->
## Commands: use `kit`

This repo is driven by [kit](https://github.com/jordond/kit). Build, test and lint with `kit`, never with `./kotlin` directly: kit picks the tool, runs it in the right directory and applies this repo's config.

| Task | Command |
| --- | --- |
| Build | `kit build` |
| Test | `kit test` |
| Build one module, one platform | `kit build -m <module> -p <platform>` |
| Test one module, one platform | `kit test -m <module> -p <platform>` |
| See a Compose screen, no device | `kit preview app <File.kt> --tree` |
| Lint and typecheck | `kit check` (`kit check --fix` applies the fixes) |
| Only what this branch changed | `kit check --affected`, `kit test --affected` |
| Run a target | `kit dev <target>` |
| Anything else in `./kotlin` | `kit kotlin <args>` |

- Targets: `app` (kotlin), `site` (astro), `api` (worker), `admin` (vite), `shared` (package). Name them to narrow a run: `kit test app`.
- Modules: `android`, `core`, `desktop`, `ios`, `web`, `buildconfig`, `licences`.
- `-m` and `-p` repeat (`-m core -m data -p jvm`). Platforms are named as the build tool names them: `jvm`, `android`, `iosSimulatorArm64`, `wasmJs`.
- To check a UI change, start with `kit preview app`, not an emulator and a screenshot. It renders the `@Preview` functions of a file (or with a name) and prints the image paths; `--tree` adds each screen as text with the source line of every element, `--changed` takes the files this branch changed, `--list` prints the names. To see what an edit changed, render with `--out <dir>` before it and `--compare <dir>` after. A state with no preview: add a `@Preview` for it. Use a device for navigation, real data, gestures and anything iOS.
- Arguments after `--` go to the underlying tool: `kit test -- <tool arguments>`.
- `--dry-run` prints the commands without running them; `--json` writes one JSON document to stdout.
- `kit --help` and `kit <command> --help` list everything else.
- A new repeatable task (a script, a multi-step command) is a kit command, not a standalone script: `.kit/commands/<name>.ts` adds `kit <name>` (see [repo commands](https://github.com/jordond/kit/blob/main/docs/commands.md)). A script file is fine only for a one-off, deleted once it has run.
- When `kit` is not on PATH, run `./.kit/node_modules/.bin/kit`.

_kit writes this block (`kit agents sync`); edit outside the markers._
<!-- kit:end -->

## The api, the dashboard, the shared package and the contract

`api/` is the Cloudflare Worker behind `https://api.pocketvcr.com`, `admin/` is the dashboard at `https://admin.pocketvcr.com` (a Vite SPA on a Worker of its own, behind Cloudflare Access), `packages/shared/` is the code the two share, and `contract/` holds the fixtures both the api and the app must read.

- Production is real. Never run `kit deploy api`, `kit deploy admin`, `kit env push`, `kit db ... --remote`, `kit config ... --remote` or any wrangler command that reaches the account: those are for the maintainers only. Without `--remote` everything is local.
- No `package.json` at the repo root: it breaks the Kotlin toolchain's Wasm test setup. `api/`, `admin/`, `packages/shared/`, `site/` and `.kit/` each install on their own, and `api/` and `admin/` take the shared package as `link:../packages/shared`.
- The dashboard is private only behind its gate. Never commit a secret or a `.dev.vars`, never set `CF_ACCESS_AUD` blank in `admin/wrangler.jsonc`, and never turn on `workers_dev` or `preview_urls` for either Worker. A test fails on either of the last two.
- No committed file names the Cloudflare account or the Access team: wrangler reads `CLOUDFLARE_ACCOUNT_ID` from `.env`, and `CF_ACCESS_TEAM_DOMAIN` is a Worker secret on the dashboard's Worker (`kit env push`), never a var. A test fails if either comes back into `api/`, `admin/` or `site/` `wrangler.jsonc`.
- The `/v1/admin/*` wire shapes live in `packages/shared/src/admin.ts`, outside the contract: the app has no notion of them.
- A change to what the app is sent is a change on both sides: the zod schema in `packages/shared`, the Kotlin model in `mobile/core/src/com/pocketvcr/core/model/config/`, and a fixture with its expected outcome in `contract/remote-config/`. A new field is optional with a default on both sides. `kit config fixtures` regenerates the generated files, and CI fails when they drift.
- A field only the server reads (a condition's criterion, an experiment's field, a promo's `conditionIds`) is stored-only: the stored zod schema and the publish check in `packages/shared`, and a stored fixture with its cases in `contract/stored-config/`, not the Kotlin model. The resolver strips it before serving, and a test fails if one reaches a response.
- `contract/catalog.json` follows the Kotlin `Pack` enum: adding a pack means updating it, or `CatalogContractTest` fails.
- D1 migrations go in `api/migrations/` (`kit db create`), and `remote_config` and `admin_audit` are append-only: their triggers refuse UPDATE and DELETE.
- The usage counts are a second D1 database, `pocketvcr-analytics` (binding `ANALYTICS`, migrations in `api/migrations-analytics/`). Its `event` table is not append-only: erasure and the prune delete.
- A usage count is a change in three places, like the config: the zod schema in `packages/shared/src/analytics-events.ts`, the Kotlin `AnalyticsEvent` in `mobile/core/src/com/pocketvcr/core/model/analytics/`, and `contract/analytics/events.json`. Every property is an enum, a flag, a bucket or a small count: never a name, a label's text, a path or an exact number.
- Check with `kit check api shared admin` and `kit test api shared admin`. `kit build api` and `kit build admin` bundle without deploying.
