// `kit config <action>`: the store display config (docs/api.md, "The contract" and "Publishing").
//
// `kit config fixtures` writes the files of contract/remote-config/ that come from the zod schema
// in packages/shared rather than by hand: default.json (what an empty document reads as) and
// schema.json (the JSON Schema of the served shape). The shared package's tests fail when the
// committed ones differ, so run this after any change to the schema and commit the result.
//
// `get`, `set`, `history` and `rollback` read and publish the stored document. They write D1 and KV
// through wrangler in api/, so they need neither the api nor the dashboard: the
// history row in D1 first, with its audit row in the same request, then the copy in KV the Worker
// serves, with packages/shared's merge and publish check, the same the api's RemoteConfigService runs.
// The local stores of `kit dev api` by default. `--remote` for the account's, which `set` and
// `rollback` write only once a person at a terminal has seen the change and typed the word they ask for.
//
// `simulate` reads the document KV holds and runs packages/shared's resolveRemoteConfig over it, the
// function the Worker runs, for the facts given as flags: it prints the served document, the
// conditions that matched and each experiment's bucket and arm. With `--spread <key>` it resolves that
// many random install ids and counts them by arm. It only ever reads, `--remote` included.
import { defineCommand, ExitCode, KitError, type KitContext, runCapture, runQuiet } from '@jordond/kit'
import { accountId, refuseWithoutAccount } from './_lib/cloudflare-account'
import { type Confirmation, confirmWrite } from './_lib/confirm'
import { jsonDiff } from './_lib/diff'
import { requireRoot } from './_lib/root'
import type * as ContractModule from '../../packages/shared/src/contract'
import type * as SharedModule from '../../packages/shared/src/index'
import type { AdminAuditEvent, ConfigFacts } from '../../packages/shared/src/index'

const ACTIONS = ['fixtures', 'get', 'set', 'history', 'rollback', 'simulate'] as const
type Action = (typeof ACTIONS)[number]

const DB = 'pocketvcr-db'
const KV_BINDING = 'CONFIG'
const HISTORY_LIMIT = 20
const SPREAD_COUNT = 1000
/**
 * What a person types to let `set` or `rollback` write the account's stores.
 */
const REMOTE_WORD = 'publish'
/**
 * The ids api/wrangler.jsonc held before the resources were made: `--remote` refuses to run on them.
 */
const PLACEHOLDER_IDS = ['00000000000000000000000000000000', '00000000-0000-0000-0000-000000000000']

type Written = { file: string; changed: boolean }

// packages/shared is imported at run time, after the check that its packages are installed, so
// only its types are imported statically.
type Contract = typeof ContractModule
export type Shared = typeof SharedModule

type Row = { version: number; data: string; actor: string | null; note: string | null; created_at: number }
type Metadata = { version: number; publishedAt: number }

const args = {
  remote: {
    type: 'boolean',
    description:
      "The account's D1 and KV, not the local ones; set and rollback show the change and ask you, at a terminal, to confirm",
  },
  note: { type: 'string', description: 'Why, kept with the version (set, rollback)' },
  limit: { type: 'number', description: `How many versions history lists (default ${HISTORY_LIMIT})` },
  platform: { type: 'string', description: 'simulate: the platform fact, android or ios' },
  'app-version': {
    type: 'string',
    description: "simulate: the app's version, as 1.2.0 (kit keeps --version for its own)",
  },
  build: { type: 'string', description: 'simulate: the build number' },
  member: { type: 'string', description: 'simulate: whether the install is a member, true or false' },
  locale: { type: 'string', description: 'simulate: the language tag, as en-CA' },
  install: { type: 'string', description: 'simulate: the install id' },
  at: { type: 'string', description: 'simulate: the time to resolve at, an ISO-8601 instant (now by default)' },
  spread: { type: 'string', description: 'simulate: count random install ids by the arm of this experiment' },
  count: { type: 'number', description: `simulate --spread: how many install ids (default ${SPREAD_COUNT})` },
} as const

export type Ctx = KitContext<typeof args>

async function requireInstalled(root: string, dir: string, probe: string, hint: string): Promise<void> {
  const path = await import('node:path')
  if (!(await Bun.file(path.join(root, dir, 'node_modules', probe, 'package.json')).exists())) {
    throw new KitError(`${dir}'s packages are not installed`, hint, ExitCode.precondition)
  }
}

/**
 * Writes each generated fixture under `root`. With `dryRun` it only says which would change.
 */
async function fixtures(root: string, dryRun: boolean): Promise<Written[]> {
  const path = await import('node:path')
  await requireInstalled(root, 'packages/shared', 'zod', 'bun install --cwd packages/shared')
  const { FixturesDirectory, GeneratedFixtures } = (await import(
    path.join(root, 'packages/shared/src/contract.ts')
  )) as Contract
  const written: Written[] = []
  for (const [name, render] of Object.entries(GeneratedFixtures)) {
    const file = path.join(FixturesDirectory, name)
    const target = Bun.file(path.join(root, file))
    const text = render()
    const changed = !(await target.exists()) || (await target.text()) !== text
    if (changed && !dryRun) await Bun.write(target, text)
    written.push({ file, changed })
  }
  return written
}

/**
 * The D1 database and KV namespace of api/wrangler.jsonc, local or the account's, through wrangler.
 */
export class Stores {
  readonly where: string

  constructor(
    private readonly api: string,
    private readonly shared: Shared,
    readonly remote: boolean,
  ) {
    this.where = remote ? `${DB} and ${KV_BINDING} (remote)` : `${DB} and ${KV_BINDING} (local)`
  }

  private get location(): string {
    return this.remote ? '--remote' : '--local'
  }

  private wrangler(...rest: string[]): string[] {
    return ['bun', 'x', 'wrangler', ...rest]
  }

  /**
   * True when the database lacks a table the publish needs: only on a dry run, which neither
   * migrates nor writes, so it reads the history as empty and says so.
   */
  noTable = false

  /**
   * Applies api/migrations to the local database, so `kit config` works before `kit dev api` has run.
   */
  async migrateLocal(): Promise<void> {
    if (this.remote) return
    const { code, output } = await runQuiet(this.wrangler('d1', 'migrations', 'apply', DB, '--local'), {
      cwd: this.api,
    })
    if (code !== 0) throw new KitError(`could not migrate the local ${DB}`, output.trim(), ExitCode.failed)
  }

  /**
   * The rows of one SQL statement, or of statement `index` of several.
   */
  async query<T>(sql: string, index = 0): Promise<T[]> {
    const { code, stdout } = await runCapture(
      this.wrangler('d1', 'execute', DB, this.location, '--json', '--command', sql),
      {
        cwd: this.api,
      },
    )
    const start = stdout.indexOf('[')
    if (code !== 0 || start === -1) {
      const hint = this.remote
        ? `Are the migrations applied? kit db list --remote shows what is pending (docs/api.md, "Deploying")`
        : 'wrangler wrote why above'
      throw new KitError(`the query on ${DB} failed`, hint, ExitCode.failed)
    }
    const statements = parseJson(stdout.slice(start), `wrangler's answer to a query on ${DB}`) as { results?: T[] }[]
    return statements[index]?.results ?? []
  }

  /**
   * The tables a publish writes that the database lacks, read without changing anything: the history
   * (migration 0001) and the audit log (0002).
   */
  async missingTables(): Promise<string[]> {
    const wanted = [this.shared.RemoteConfigTable, this.shared.AdminAuditTable]
    const rows = await this.query<{ name: string }>(
      `SELECT name FROM sqlite_master WHERE type = 'table' AND name IN (${wanted.map(sql).join(', ')})`,
    )
    return wanted.filter((name) => !rows.some((row) => row.name === name))
  }

  async latest(): Promise<Row | undefined> {
    if (this.noTable) return undefined
    const [row] = await this.query<Row>(`SELECT * FROM ${this.shared.RemoteConfigTable} ORDER BY version DESC LIMIT 1`)
    return row
  }

  /**
   * The distinct experiment keys of every version, for the cap on keys ever published. A read.
   */
  async experimentKeys(): Promise<string[]> {
    if (this.noTable) return []
    return (await this.query<{ key: string }>(this.shared.ExperimentKeysQuery)).map(({ key }) => key)
  }

  async at(version: number): Promise<Row | undefined> {
    if (this.noTable) return undefined
    const [row] = await this.query<Row>(`SELECT * FROM ${this.shared.RemoteConfigTable} WHERE version = ${version}`)
    return row
  }

  async history(limit: number): Promise<Omit<Row, 'data'>[]> {
    if (this.noTable) return []
    return this.query(
      `SELECT version, actor, note, created_at FROM ${this.shared.RemoteConfigTable} ORDER BY version DESC LIMIT ${limit}`,
    )
  }

  /**
   * Appends `document` as version `base + 1`, with the audit log's row for it (`eventType`), only
   * while `base` (0 for none) is still the newest version, as the api's service does
   * (`D1RemoteConfigHistoryRepo.appendIfNewest`). Gives the version, or null when another publish
   * landed since `base` was read, in which case neither row is written.
   *
   * Both statements go in one `wrangler d1 execute` and carry the same condition. The audit row goes
   * first and does not touch the history, so both see the same newest version and both land or
   * neither does, whether or not D1 runs them as one transaction (docs/api.md, "Publishing").
   * wrangler takes no bound values, so the api's statements are written again here with the values
   * spelled in. `test/config-append.test.ts` fails when the two drift apart.
   */
  async appendIfNewest(
    document: unknown,
    { actor, note, createdAt }: { actor: string; note: string | null; createdAt: number },
    { eventType, base }: { eventType: AdminAuditEvent; base: number },
  ): Promise<number | null> {
    const history = this.shared.RemoteConfigTable
    const noted = note === null ? 'NULL' : sql(note)
    const newest = `(SELECT coalesce(max(version), 0) FROM ${history})`
    const version = base + 1
    const [row] = await this.query<{ version: number }>(
      `INSERT INTO ${this.shared.AdminAuditTable} (at, actor, event_type, subject_id, data) SELECT ${createdAt}, ${sql(actor)}, ${sql(eventType)}, ${sql(history)}, json_object('version', ${version}, 'note', ${noted}) WHERE ${newest} = ${base}; ` +
        `INSERT INTO ${history} (version, data, actor, note, created_at) SELECT ${version}, ${sql(JSON.stringify(document))}, ${sql(actor)}, ${noted}, ${createdAt} WHERE ${newest} = ${base} RETURNING version`,
      1,
    )
    return row?.version ?? null
  }

  async read(): Promise<{ text: string; metadata: Metadata | null } | undefined> {
    const key = this.shared.RemoteConfigKey
    const listed = await runCapture(
      this.wrangler('kv', 'key', 'list', '--binding', KV_BINDING, '--prefix', key, this.location),
      { cwd: this.api },
    )
    if (listed.code !== 0)
      throw new KitError(`could not list ${KV_BINDING}`, 'wrangler wrote why above', ExitCode.failed)
    const keys = parseJson(listed.stdout.slice(listed.stdout.indexOf('[')), `wrangler's listing of ${KV_BINDING}`) as {
      name: string
      metadata?: Metadata
    }[]
    const entry = keys.find((each) => each.name === key)
    if (entry === undefined) return undefined
    const got = await runCapture(this.wrangler('kv', 'key', 'get', key, '--binding', KV_BINDING, this.location), {
      cwd: this.api,
    })
    if (got.code !== 0) throw new KitError(`could not read ${key} from ${KV_BINDING}`, undefined, ExitCode.failed)
    return { text: got.stdout, metadata: entry.metadata ?? null }
  }

  async put(document: unknown, metadata: Metadata): Promise<void> {
    const { code, output } = await runQuiet(
      this.wrangler(
        'kv',
        'key',
        'put',
        this.shared.RemoteConfigKey,
        JSON.stringify(document),
        '--binding',
        KV_BINDING,
        '--metadata',
        JSON.stringify(metadata),
        this.location,
      ),
      { cwd: this.api },
    )
    if (code !== 0) {
      throw new KitError(
        `writing v${metadata.version} to ${KV_BINDING} failed: ${output.trim()}`,
        undefined,
        ExitCode.failed,
      )
    }
  }
}

/**
 * `text` as JSON, or a KitError naming `what` when it is not.
 */
function parseJson(text: string, what: string): unknown {
  try {
    return JSON.parse(text) as unknown
  } catch (err) {
    throw new KitError(`${what} is not JSON: ${(err as Error).message}`, text.slice(0, 200), ExitCode.failed)
  }
}

/**
 * A SQLite string literal. Every statement goes to wrangler as one argv element, never through a shell.
 */
function sql(value: string): string {
  return `'${value.replace(/'/g, "''")}'`
}

/**
 * `--remote` runs only once api/wrangler.jsonc names the account's real namespace and database.
 */
async function refusePlaceholders(api: string): Promise<void> {
  const text = await Bun.file(`${api}/wrangler.jsonc`).text()
  const placeholder = PLACEHOLDER_IDS.find((id) => text.includes(`"${id}"`))
  if (placeholder !== undefined) {
    throw new KitError(
      `api/wrangler.jsonc still has the placeholder id ${placeholder}, so --remote has no store to write`,
      'Make the KV namespace and the D1 database and put their ids in api/wrangler.jsonc (docs/api.md, "Deploying")',
      ExitCode.precondition,
    )
  }
}

/**
 * The document an argument names: JSON itself, or `@<file>` of JSON.
 */
async function documentOf(argument: string): Promise<unknown> {
  const text = argument.startsWith('@') ? await readFile(argument.slice(1)) : argument
  try {
    return JSON.parse(text) as unknown
  } catch (err) {
    throw new KitError(
      `not JSON: ${(err as Error).message}`,
      `kit config set '{"store":{"featured":["card"]}}'`,
      ExitCode.usage,
    )
  }
}

async function readFile(path: string): Promise<string> {
  const file = Bun.file(path)
  if (!(await file.exists())) throw new KitError(`no file ${path}`, undefined, ExitCode.usage)
  return file.text()
}

async function actor(): Promise<string> {
  const { userInfo } = await import('node:os')
  return `cli:${userInfo().username}`
}

const versionOf = (text: string | undefined): number => {
  const version = Number(text)
  if (!Number.isInteger(version) || version < 1) {
    throw new KitError('rollback takes a version number', 'kit config rollback 3', ExitCode.usage)
  }
  return version
}

/**
 * What {@link publish} needs of the stores: {@link Stores}, or a test's fake that records the writes.
 */
export type PublishStores = Pick<Stores, 'remote' | 'where' | 'experimentKeys' | 'appendIfNewest' | 'put' | 'latest'>

/**
 * What `set` and `rollback` need of the stores.
 */
export type ActionStores = PublishStores & Pick<Stores, 'at'>

/**
 * How a remote write is confirmed: the terminal by default, a test's own prompt and output otherwise.
 */
export type Asking = Pick<Confirmation, 'prompt' | 'show'>

type Publication = {
  document: unknown
  note: string | null
  eventType: AdminAuditEvent
  /**
   * The newest version when the document was made, 0 for none.
   */
  base: number
  /**
   * That version's document, which a remote write shows its changes against, or undefined for none.
   */
  current: unknown
  restoring?: number
}

/**
 * Writes the publication's document, checked, to D1 with its audit row, then KV. With `--dry-run`,
 * prints what would be written. A write to the account's stores first shows what changes and
 * where, and goes on only once a person at a terminal has typed {@link REMOTE_WORD}.
 */
async function publish(
  ctx: Ctx,
  stores: PublishStores,
  shared: Shared,
  { document, note, eventType, base, current, restoring }: Publication,
  asking: Asking,
) {
  const checked = shared.checkForPublish(document, { experimentKeysEverPublished: await stores.experimentKeys() })
  if (!checked.ok) {
    throw new KitError(`not published: the document does not pass\n${checked.message}`, undefined, ExitCode.failed)
  }
  for (const warning of checked.warnings) ctx.log.warn(`${warning.path.join('.')}: ${warning.message}`)
  const by = await actor()
  if (ctx.flags.dryRun) {
    if (ctx.flags.json) {
      process.stdout.write(`${JSON.stringify({ written: false, actor: by, note, config: checked.config })}\n`)
      return
    }
    ctx.log.info(`would append to ${stores.where}, as ${by}${note === null ? '' : `, noted "${note}"`}:`)
    process.stdout.write(`${JSON.stringify(checked.config, null, 2)}\n`)
    return
  }
  if (stores.remote) {
    const what = restoring === undefined ? 'Publishing' : `Restoring v${restoring}`
    const changes = jsonDiff(current, checked.config)
    const shown =
      current === undefined
        ? ['Nothing is published yet. The document:', ...JSON.stringify(checked.config, null, 2).split('\n')]
        : changes.length === 0
          ? [`No change from v${base}.`]
          : [`Changes from v${base}, the version live now:`, ...changes]
    await confirmWrite({
      target: [
        ...shown,
        '',
        `${what} to production as v${base + 1}, as ${by}${note === null ? '' : `, noted "${note}"`}:`,
        `  the remote D1 database ${DB}: a row in ${shared.RemoteConfigTable} and one in ${shared.AdminAuditTable}`,
        `  the remote KV namespace bound as ${KV_BINDING}: the key ${shared.RemoteConfigKey}, which the live Worker serves`,
      ],
      word: REMOTE_WORD,
      interactive: ctx.flags.interactive,
      ...asking,
    })
  }
  const publishedAt = Date.now()
  const version = await stores.appendIfNewest(
    checked.config,
    { actor: by, note, createdAt: publishedAt },
    { eventType, base },
  )
  if (version === null) {
    throw new KitError(
      `not published: another version was published after v${base} was read, and nothing was written`,
      'Run it again: it merges over the newest version',
      ExitCode.failed,
    )
  }
  // The row is in D1 now. Whatever fails from here leaves KV serving the version before, so say so.
  try {
    await stores.put(checked.config, { version, publishedAt })
    // As the service does: KV has no compare-and-swap, so when another publish appended a later row
    // while this one wrote, put that one back.
    const newest = await stores.latest()
    if (newest !== undefined && newest.version > version) {
      await stores.put(parseJson(newest.data, `v${newest.version} in ${DB}`), {
        version: newest.version,
        publishedAt: newest.created_at,
      })
    }
  } catch (err) {
    const cause = err instanceof KitError ? err.message : (err as Error).message
    throw new KitError(
      `v${version} is in ${DB} but not in ${KV_BINDING}, which still serves the version before: ${cause}`,
      `kit config rollback ${version}${stores.remote ? ' --remote' : ''}, or publishing again, writes it to ${KV_BINDING}`,
      ExitCode.failed,
    )
  }
  if (ctx.flags.json) {
    process.stdout.write(`${JSON.stringify({ written: true, version, publishedAt, config: checked.config })}\n`)
    return
  }
  ctx.log.success(`published v${version} to ${stores.where}`)
}

/**
 * `kit config set <argument>`: merges the document `argument` gives over the newest version and publishes it.
 */
export async function setConfig(
  ctx: Ctx,
  stores: ActionStores,
  shared: Shared,
  argument: string | undefined,
  note: string | null,
  asking: Asking = {},
): Promise<void> {
  if (argument === undefined) {
    throw new KitError('set takes a document', `kit config set '<json>' or kit config set @file.json`, ExitCode.usage)
  }
  const partial = await documentOf(argument)
  const latest = await stores.latest()
  const current = latest === undefined ? undefined : parseJson(latest.data, `v${latest.version} in ${DB}`)
  const merged = shared.mergeConfig(current ?? {}, partial)
  await publish(
    ctx,
    stores,
    shared,
    { document: merged, note, eventType: shared.AdminAuditEvent.ConfigPublish, base: latest?.version ?? 0, current },
    asking,
  )
}

/**
 * `kit config rollback <version>`: publishes that version's document again, as a new version.
 */
export async function rollbackConfig(
  ctx: Ctx,
  stores: ActionStores,
  shared: Shared,
  versionText: string | undefined,
  note: string | null,
  asking: Asking = {},
): Promise<void> {
  const version = versionOf(versionText)
  const row = await stores.at(version)
  if (row === undefined) throw new KitError(`there is no version ${version}`, 'kit config history', ExitCode.failed)
  const latest = await stores.latest()
  await publish(
    ctx,
    stores,
    shared,
    {
      document: parseJson(row.data, `v${version} in ${DB}`),
      note: note ?? `rollback to v${version}`,
      eventType: shared.AdminAuditEvent.ConfigRollback,
      base: latest?.version ?? 0,
      current: latest === undefined ? undefined : parseJson(latest.data, `v${latest.version} in ${DB}`),
      restoring: version,
    },
    asking,
  )
}

async function storeAction(ctx: Ctx, root: string, action: Exclude<Action, 'fixtures'>, more: string[]) {
  const path = await import('node:path')
  const api = path.join(root, 'api')
  await requireInstalled(root, 'packages/shared', 'zod', 'bun install --cwd packages/shared')
  await requireInstalled(root, 'api', 'wrangler', 'bun install --cwd api')
  const remote = ctx.args.remote === true
  if (remote && accountId(process.env) === undefined) refuseWithoutAccount(`kit config ${action} --remote`)
  if (remote) await refusePlaceholders(api)
  const shared = (await import(path.join(root, 'packages/shared/src/index.ts'))) as Shared
  const stores = new Stores(api, shared, remote)
  const readOnly = action === 'get' || action === 'simulate'
  if (!ctx.flags.dryRun && !readOnly) await stores.migrateLocal()
  // Before anything is written: a database without the history or the audit log (migration 0001 or
  // 0002 not applied) gets the hint, and no version row lands without its audit row.
  const missing = readOnly ? [] : await stores.missingTables()
  if (missing.length > 0 && !ctx.flags.dryRun && (action === 'set' || action === 'rollback')) {
    throw new KitError(
      `${DB} (${remote ? 'remote' : 'local'}) has no ${missing.join(' or ')} table, so nothing was published`,
      `Apply the migrations first: kit db list${remote ? ' --remote' : ''} shows what is pending (docs/api.md, "Deploying")`,
      ExitCode.precondition,
    )
  }
  if (missing.length > 0 && ctx.flags.dryRun) {
    stores.noTable = missing.includes(shared.RemoteConfigTable)
    ctx.log.warn(
      remote
        ? `${DB} (remote) has no ${missing.join(' or ')} table: apply the migrations before publishing; the real run refuses (docs/api.md, "Deploying")`
        : `${DB} (local) has no ${missing.join(' or ')} table yet; a run without --dry-run applies the migrations`,
    )
  }
  const note = typeof ctx.args.note === 'string' ? ctx.args.note : null

  switch (action) {
    case 'get': {
      const stored = await stores.read()
      if (ctx.flags.json) {
        const config =
          stored === undefined ? null : parseJson(stored.text, `${shared.RemoteConfigKey} in ${KV_BINDING}`)
        process.stdout.write(`${JSON.stringify({ config, metadata: stored?.metadata ?? null })}\n`)
        return
      }
      if (stored === undefined) {
        ctx.log.warn(`${stores.where}: nothing published; the Worker serves the default`)
        return
      }
      const { metadata } = stored
      ctx.log.dim(
        metadata === null
          ? `${stores.where}: no version recorded`
          : `${stores.where}: v${metadata.version}, published ${new Date(metadata.publishedAt).toISOString()}`,
      )
      process.stdout.write(
        `${JSON.stringify(parseJson(stored.text, `${shared.RemoteConfigKey} in ${KV_BINDING}`), null, 2)}\n`,
      )
      return
    }
    case 'set': {
      await setConfig(ctx, stores, shared, more[0], note)
      return
    }
    case 'rollback': {
      await rollbackConfig(ctx, stores, shared, more[0], note)
      return
    }
    case 'simulate': {
      await simulate(ctx, stores, shared)
      return
    }
    case 'history': {
      const limit =
        typeof ctx.args.limit === 'number' && ctx.args.limit > 0 ? Math.floor(ctx.args.limit) : HISTORY_LIMIT
      const rows = await stores.history(limit)
      if (ctx.flags.json) {
        process.stdout.write(`${JSON.stringify({ versions: rows })}\n`)
        return
      }
      if (rows.length === 0) {
        ctx.log.warn(`${stores.where}: nothing published yet`)
        return
      }
      ctx.log.dim(stores.where)
      for (const row of rows) {
        const note = row.note === null ? '' : `  ${row.note}`
        process.stdout.write(`v${row.version}  ${new Date(row.created_at).toISOString()}  ${row.actor ?? '-'}${note}\n`)
      }
    }
  }
}

/**
 * The facts the flags give, as the Worker reads them from the headers.
 */
function factsOf(ctx: Ctx): ConfigFacts {
  const facts: ConfigFacts = {}
  const text = (value: unknown): string | undefined =>
    typeof value === 'string' && value.trim() !== ''
      ? value.trim()
      : typeof value === 'number'
        ? String(value)
        : undefined
  const { platform, build, locale, install, member } = ctx.args
  const version = ctx.args['app-version']
  const set = (key: Exclude<keyof ConfigFacts, 'member'>, value: unknown) => {
    const given = text(value)
    if (given !== undefined) facts[key] = given
  }
  set('platform', platform)
  set('version', version)
  set('build', build)
  set('locale', locale)
  set('install', install)
  if (member !== undefined) {
    if (member !== 'true' && member !== 'false') {
      throw new KitError('--member takes true or false', 'kit config simulate --member false', ExitCode.usage)
    }
    facts.member = member === 'true'
  }
  return facts
}

/**
 * Resolves the document KV holds for the facts of the flags, through packages/shared's
 * resolveRemoteConfig, and prints what the Worker would serve and why. Reads only.
 */
async function simulate(ctx: Ctx, stores: Stores, shared: Shared) {
  const at = typeof ctx.args.at === 'string' ? ctx.args.at : undefined
  if (at !== undefined && !shared.isInstant(at)) {
    throw new KitError(`--at ${at} is not an instant`, 'kit config simulate --at 2026-12-24T09:00:00Z', ExitCode.usage)
  }
  const now = at === undefined ? Date.now() : Date.parse(at)
  const kept = await stores.read()
  const stored = shared.readStoredRemoteConfig(
    kept === undefined ? {} : parseJson(kept.text, `${shared.RemoteConfigKey} in ${KV_BINDING}`),
  )
  const facts = factsOf(ctx)
  const source =
    kept === undefined
      ? `${stores.where}: nothing published, so the default`
      : `${stores.where}: v${kept.metadata?.version ?? '?'}`

  const key = typeof ctx.args.spread === 'string' ? ctx.args.spread : undefined
  if (key !== undefined) {
    const count = typeof ctx.args.count === 'number' && ctx.args.count > 0 ? Math.floor(ctx.args.count) : SPREAD_COUNT
    const arms: Record<string, number> = {}
    let known = false
    for (let n = 0; n < count; n++) {
      const outcome = shared
        .resolveRemoteConfig(stored, { ...facts, install: crypto.randomUUID() }, now)
        .experiments.find((each) => each.key === key)
      if (outcome !== undefined) known = true
      const arm = outcome?.variant ?? `(none: ${outcome?.reason ?? 'no such experiment'})`
      arms[arm] = (arms[arm] ?? 0) + 1
    }
    if (!known) {
      throw new KitError(`${source} has no experiment ${key}`, 'kit config simulate --json lists them', ExitCode.failed)
    }
    if (ctx.flags.json) {
      process.stdout.write(
        `${JSON.stringify({ experiment: key, count, facts, at: new Date(now).toISOString(), arms })}\n`,
      )
      return
    }
    ctx.log.dim(`${source}; ${count} random install ids, at ${new Date(now).toISOString()}`)
    for (const [arm, n] of Object.entries(arms).sort(([a], [b]) => a.localeCompare(b))) {
      process.stdout.write(`${arm.padEnd(24)} ${String(n).padStart(6)}  ${((n / count) * 100).toFixed(1)}%\n`)
    }
    return
  }

  const resolved = shared.resolveRemoteConfig(stored, facts, now)
  if (ctx.flags.json) {
    process.stdout.write(`${JSON.stringify({ facts, at: new Date(now).toISOString(), ...resolved })}\n`)
    return
  }
  ctx.log.dim(`${source}; resolved at ${new Date(now).toISOString()} for ${JSON.stringify(facts)}`)
  process.stdout.write(`${JSON.stringify(resolved.config, null, 2)}\n`)
  process.stdout.write(
    `\nconditions matched: ${resolved.matched.length === 0 ? 'none' : resolved.matched.join(', ')}\n`,
  )
  for (const { path, conditionId } of resolved.overrides) process.stdout.write(`override ${path} by ${conditionId}\n`)
  for (const { key: name, bucket, variant, reason } of resolved.experiments) {
    const where = bucket === null ? '' : `, bucket ${bucket}`
    process.stdout.write(`experiment ${name}: ${variant ?? `no arm (${reason})`}${where}\n`)
  }
  if (resolved.droppedPromos.length > 0) process.stdout.write(`promos dropped: ${resolved.droppedPromos.join(', ')}\n`)
  if (resolved.skipped.length > 0) {
    process.stdout.write(`skipped, not a leaf or not its type: ${resolved.skipped.join(', ')}\n`)
  }
}

// It replaces kit's own `kit config`, which prints the resolved kit.config.ts. `kit config` with no
// action still does that.
export default defineCommand({
  description:
    'Print the resolved kit.config.ts; `kit config fixtures|get|set|history|rollback|simulate` works on the store display config',
  group: 'Develop',
  override: true,
  args,
  examples: [
    'kit config                                   # the resolved kit.config.ts, as JSON',
    'kit config fixtures                          # write the contract files the schema makes',
    'kit config get                               # the document the local Worker serves',
    `kit config set '{"store":{"featured":["card"]}}' --note "card first"`,
    'kit config set @display.json --dry-run       # print the merged document, write nothing',
    'kit config history',
    'kit config rollback 3',
    'kit config get --remote                      # the same, against the account',
    `kit config set @display.json --remote        # production: shows the change, asks you to type "${REMOTE_WORD}"`,
    'kit config simulate --platform ios --app-version 1.2 --member false --install <id>',
    'kit config simulate --spread flyer_after_tap --count 1000',
  ].join('\n'),
  async run(ctx) {
    const [action, ...more] = ctx.positionals
    if (action === undefined) return ctx.builtin('config')
    const root = requireRoot(ctx, 'kit config')
    if (!(ACTIONS as readonly string[]).includes(action)) {
      throw new KitError(`kit config takes one action: ${ACTIONS.join(', ')}`, 'kit config --help', ExitCode.usage)
    }
    if (action !== 'fixtures') return storeAction(ctx, root, action as Exclude<Action, 'fixtures'>, more)
    if (more.length > 0)
      throw new KitError('kit config fixtures takes no arguments', 'kit config fixtures', ExitCode.usage)
    const written = await fixtures(root, ctx.flags.dryRun)
    if (ctx.flags.json) {
      process.stdout.write(`${JSON.stringify({ files: written, written: !ctx.flags.dryRun })}\n`)
      return
    }
    for (const { file, changed } of written) {
      if (!changed) ctx.log.info(`${file} is up to date`)
      else ctx.log.success(`${ctx.flags.dryRun ? 'would write' : 'wrote'} ${file}`)
    }
  },
})
