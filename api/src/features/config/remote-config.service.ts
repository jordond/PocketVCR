import {
  AdminAuditEvent,
  type AdminConfigVersionDocument,
  type AdminStoredConfig,
  checkForPublish,
  ExperimentKeysEverMax,
  mergeConfig,
  type PublishedRemoteConfig,
  type PublishWarning,
} from '@pocketvcr/shared'
import { AppError, ErrorCode } from '../../errors'
import { D1RemoteConfigHistoryRepo, type RemoteConfigVersion } from './remote-config.history.repo'
import { KvRemoteConfigRepo, type StoredSnapshot } from './remote-config.kv.repo'

/**
 * What a publish or a rollback wrote: the new history row, its document and when, in epoch ms, and
 * what the check warned of, which did not stop it.
 */
export type Published = {
  version: number
  config: PublishedRemoteConfig
  publishedAt: number
  warnings: PublishWarning[]
}

type Author = { actor: string | null; note?: string | null }

/**
 * The newest version a change was made against: a version, or `null` or `0` for nothing published.
 * Absent, the service uses the version it reads itself.
 */
type BaseVersion = number | null | undefined

const DefaultHistoryLimit = 20

/**
 * A row's document as the admin routes answer it: a JSON object, or `{}` for a row that holds anything else.
 */
const asObject = (data: unknown): Record<string, unknown> =>
  typeof data === 'object' && data !== null && !Array.isArray(data) ? (data as Record<string, unknown>) : {}

/**
 * How many times a change with no base of the caller's is tried again when another lands first.
 */
const MaxAttempts = 3

const conflict = (base: number, newest: number): AppError =>
  new AppError(
    ErrorCode.Conflict,
    newest === base
      ? `The config kept changing while this was published; nothing was written. Try again.`
      : `This was made against ${base === 0 ? 'nothing published' : `v${base}`}, but v${newest} is the newest now; nothing was written. Reload and try again.`,
    409,
  )

/**
 * Publishing the store display config (docs/api.md, "Publishing"). D1 keeps every published document
 * and is the truth. KV keeps a copy of the newest, which is what `GET /v1/config` serves.
 *
 * A write goes to D1 first and KV second, so a published document always has its history row: when
 * the KV write fails, the error reaches the caller, KV serves the document before, and the next
 * publish brings it level. `kit config` writes the stores through wrangler in the same order with the
 * same shared merge and check (`.kit/commands/config.ts`). The dashboard's admin routes call it
 * (`admin-config.routes.ts`).
 *
 * Every publish and rollback writes its row of the audit log (`admin_audit`) in the same D1 batch as
 * its version, so the log has a row for each version this service writes.
 *
 * No lost updates. A version is appended only while the version the change was based on is still the
 * newest (`appendIfNewest`). A caller that names its base (`BaseVersion`) gets a 409 `CONFLICT` when
 * another version has landed since. A caller that does not is protected all the same: the service
 * bases the change on the version it read, and when another lands between the read and the write it
 * reads, merges and checks again, up to `MaxAttempts` times, so a merge is never applied over a stale
 * document.
 */
export class RemoteConfigService {
  constructor(
    private readonly kv: KvRemoteConfigRepo,
    private readonly history: D1RemoteConfigHistoryRepo,
    private readonly now: () => number = Date.now,
  ) {}

  static from(env: Cloudflare.Env): RemoteConfigService {
    return new RemoteConfigService(new KvRemoteConfigRepo(env.CONFIG), new D1RemoteConfigHistoryRepo(env.DB))
  }

  /**
   * The document KV serves, the default when there is none or it cannot be read.
   */
  async read(): Promise<StoredSnapshot> {
    return this.kv.read()
  }

  /**
   * The newest `limit` published documents, newest first. With `before`, only those older than that version.
   */
  async versions(limit = DefaultHistoryLimit, before?: number): Promise<RemoteConfigVersion[]> {
    return this.history.history(limit, before)
  }

  /**
   * Version `version` as written, its document a JSON object (`{}` when the row holds anything else).
   */
  async version(version: number): Promise<AdminConfigVersionDocument> {
    const row = await this.history.at(version)
    if (row === undefined) throw new AppError(ErrorCode.NotFound, `There is no config version ${version}`, 404)
    return {
      version: row.version,
      publishedAt: row.createdAt,
      actor: row.actor,
      note: row.note,
      config: asObject(row.data),
    }
  }

  /**
   * Merges `partial` over the newest published document, read from D1 and not from KV, which may be
   * behind. Checks the whole result for publishing. Appends it to D1, then writes it to KV. Throws a
   * 400 `AppError` naming every problem when the merged document does not pass, and a 409 one when
   * `base` is given and is not the newest version, before or during the write.
   */
  async publish(partial: unknown, author: Author, base?: BaseVersion): Promise<Published> {
    return this.attempt(base, AdminAuditEvent.ConfigPublish, author.actor, author.note ?? null, (latest) =>
      mergeConfig(latest?.data ?? {}, partial),
    )
  }

  /**
   * Publishes version `version`'s document again, whole and as it was, as a new row noted
   * `rollback to v<version>`. Throws a 404 `AppError` when there is no such version, and a 400 one
   * when the document no longer passes the check (it names a pack this release has dropped, say).
   */
  async rollback(version: number, author: Author, base?: BaseVersion): Promise<Published> {
    const row = await this.history.at(version)
    if (row === undefined) throw new AppError(ErrorCode.NotFound, `There is no config version ${version}`, 404)
    const note = author.note ?? `rollback to v${version}`
    return this.attempt(base, AdminAuditEvent.ConfigRollback, author.actor, note, () => row.data)
  }

  /**
   * The newest published document as D1 holds it, the truth, with who wrote it and why: what the
   * dashboard edits. Not the served document and not KV's copy, which may be behind. `{}` at version
   * null when nothing is published.
   */
  async stored(): Promise<AdminStoredConfig> {
    const [latest, { metadata }, keys] = await Promise.all([
      this.history.latest(),
      this.kv.read(),
      this.history.experimentKeys(),
    ])
    const served = metadata === null ? null : { version: metadata.version, publishedAt: metadata.publishedAt }
    const experimentKeys = { keys, cap: ExperimentKeysEverMax }
    if (latest === undefined) {
      return { config: {}, version: null, publishedAt: null, actor: null, note: null, served, experimentKeys }
    }
    return {
      config: asObject(latest.data),
      version: latest.version,
      publishedAt: latest.createdAt,
      actor: latest.actor,
      note: latest.note,
      served,
      experimentKeys,
    }
  }

  /**
   * Reads the newest version, makes the document from it (`documentOf`), checks it and appends it
   * only while that version is still the newest. With a `base` of the caller's, a newest version that
   * is not `base` is a 409 at once. Without one, a version that lands first sends it round again.
   */
  private async attempt(
    base: BaseVersion,
    eventType: AdminAuditEvent,
    actor: string | null,
    note: string | null,
    documentOf: (latest: RemoteConfigVersion | undefined) => unknown,
  ): Promise<Published> {
    const expected = base === undefined ? undefined : (base ?? 0)
    let newest = 0
    for (let attempt = 0; attempt < MaxAttempts; attempt++) {
      const latest = await this.history.latest()
      newest = latest?.version ?? 0
      if (expected !== undefined && newest !== expected) throw conflict(expected, newest)
      const checked = checkForPublish(documentOf(latest), {
        experimentKeysEverPublished: await this.history.experimentKeys(),
      })
      if (!checked.ok) throw new AppError(ErrorCode.BadRequest, checked.message, 400, checked.problems)
      const publishedAt = this.now()
      const version = await this.history.appendIfNewest(
        checked.config,
        { actor, note, createdAt: publishedAt },
        { eventType, base: newest },
      )
      if (version !== null)
        return { ...(await this.serve(version, checked.config, publishedAt)), warnings: checked.warnings }
      if (expected !== undefined) throw conflict(expected, (await this.history.latest())?.version ?? 0)
    }
    throw conflict(newest, newest)
  }

  /**
   * Writes the version just appended to KV, then brings KV level with any later one.
   */
  private async serve(
    version: number,
    config: PublishedRemoteConfig,
    publishedAt: number,
  ): Promise<Omit<Published, 'warnings'>> {
    await this.kv.put(config, { version, publishedAt })
    await this.levelKv(version)
    return { version, config, publishedAt }
  }

  /**
   * KV has no compare-and-swap, so two publishes at once can land their KV writes in either order and
   * leave KV on the older one. After its own write, a publish reads D1's newest row again and, when a
   * later one has been appended since `written`, writes that one to KV too. So the publish that
   * finishes last leaves KV on the newest row it saw. Only a third publish whose KV write is overtaken
   * in flight can still leave KV behind, and any later publish brings it level.
   */
  private async levelKv(written: number): Promise<void> {
    const [newest] = await this.history.history(1)
    if (newest === undefined || newest.version <= written) return
    // As it was written: it passed the check when it was appended, and the Worker reads it leniently.
    await this.kv.put(newest.data, { version: newest.version, publishedAt: newest.createdAt })
  }
}
