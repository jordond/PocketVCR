import { checkForPublish, mergeConfig, readStoredRemoteConfig, type StoredRemoteConfig } from '@pocketvcr/shared'
import { AppError, ErrorCode } from '../../errors'
import type { D1RemoteConfigHistoryRepo, RemoteConfigVersion } from './remote-config.history.repo'
import type { KvRemoteConfigRepo, StoredSnapshot } from './remote-config.kv'

/** What a publish or a rollback wrote: the new history row, its document and when, in epoch ms. */
export type Published = { version: number; config: StoredRemoteConfig; publishedAt: number }

export type Author = { actor: string | null; note?: string | null }

const DefaultHistoryLimit = 20

/**
 * Publishing the store display config (docs/api.md, "Publishing"). D1 keeps every published document
 * and is the truth; KV keeps a copy of the newest, which is what `GET /v1/config` serves.
 *
 * A write goes to D1 first and KV second, so a published document always has its history row: when
 * the KV write fails, the error reaches the caller, KV serves the document before, and the next
 * publish brings it level. `kit config` writes the stores through wrangler in the same order with the
 * same shared merge and check (`.kit/commands/config.ts`). No route writes yet: the dashboard's admin
 * routes (milestone 7) will call this.
 */
export class RemoteConfigService {
  constructor(
    private readonly kv: KvRemoteConfigRepo,
    private readonly history: D1RemoteConfigHistoryRepo,
    private readonly now: () => number = Date.now,
  ) {}

  /** The document KV serves, the default when there is none or it cannot be read. */
  async read(): Promise<StoredSnapshot> {
    return this.kv.read()
  }

  /** The newest [limit] published documents, newest first. */
  async versions(limit = DefaultHistoryLimit): Promise<RemoteConfigVersion[]> {
    return this.history.history(limit)
  }

  /**
   * Merges [partial] over the newest published document, read from D1 and not from KV, which may be
   * behind; checks the whole result for publishing; appends it to D1, then writes it to KV. Throws a
   * 400 `AppError` naming every problem when the merged document does not pass.
   */
  async publish(partial: unknown, author: Author): Promise<Published> {
    const latest = await this.history.latest()
    const merged = mergeConfig(latest?.data ?? {}, partial)
    return this.write(merged, author.actor, author.note ?? null)
  }

  /**
   * Publishes version [version]'s document again, whole and as it was, as a new row noted
   * `rollback to v<version>`. Throws a 404 `AppError` when there is no such version, and a 400 one
   * when the document no longer passes the check (it names a pack this release has dropped, say).
   */
  async rollback(version: number, author: Author): Promise<Published> {
    const row = await this.history.at(version)
    if (row === undefined) throw new AppError(ErrorCode.NotFound, `There is no config version ${version}`, 404)
    return this.write(row.data, author.actor, author.note ?? `rollback to v${version}`)
  }

  private async write(document: unknown, actor: string | null, note: string | null): Promise<Published> {
    const checked = checkForPublish(document)
    if (!checked.ok) throw new AppError(ErrorCode.BadRequest, checked.message, 400)
    const publishedAt = this.now()
    const version = await this.history.append(checked.config, { actor, note, createdAt: publishedAt })
    await this.kv.put(checked.config, { version, publishedAt })
    await this.levelKv(version)
    return { version, config: checked.config, publishedAt }
  }

  /**
   * KV has no compare-and-swap, so two publishes at once can land their KV writes in either order and
   * leave KV on the older one. After its own write, a publish reads D1's newest row again and, when a
   * later one has been appended since [written], writes that one to KV too. So the publish that
   * finishes last leaves KV on the newest row it saw; only a third publish whose KV write is overtaken
   * in flight can still leave KV behind, and any later publish brings it level.
   */
  private async levelKv(written: number): Promise<void> {
    const [newest] = await this.history.history(1)
    if (newest === undefined || newest.version <= written) return
    await this.kv.put(readStoredRemoteConfig(newest.data), { version: newest.version, publishedAt: newest.createdAt })
  }
}
