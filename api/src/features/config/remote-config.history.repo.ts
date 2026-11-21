import { RemoteConfigTable } from '@pocketvcr/shared'

/** One published document, as `history` lists it. `data` is as written: parse it to read it. */
export type RemoteConfigVersion = {
  version: number
  data: unknown
  actor: string | null
  note: string | null
  createdAt: number
}

type RemoteConfigRow = { version: number; data: string; actor: string | null; note: string | null; created_at: number }

const Columns = 'version, data, actor, note, created_at'

/**
 * Every published document, in D1's `remote_config` table (`migrations/0001_remote_config.sql`):
 * append-only, one row a publish or a rollback. The truth of what is published, which KV copies.
 * Nothing serves from it, so nothing caches it: every read here is a fresh query.
 *
 * Documents come back as written and unparsed. The single check belongs on the merged result of a
 * publish, so a row an older, looser check let through cannot block the publish that fixes it.
 */
export class D1RemoteConfigHistoryRepo {
  constructor(private readonly db: D1Database) {}

  /** The newest [limit] rows, newest first. */
  async history(limit: number): Promise<RemoteConfigVersion[]> {
    const { results } = await this.db
      .prepare(`SELECT ${Columns} FROM ${RemoteConfigTable} ORDER BY version DESC LIMIT ?`)
      .bind(limit)
      .all<RemoteConfigRow>()
    return results.map(toVersion)
  }

  /** The newest row, or undefined when nothing has been published. */
  async latest(): Promise<RemoteConfigVersion | undefined> {
    const row = await this.db
      .prepare(`SELECT ${Columns} FROM ${RemoteConfigTable} ORDER BY version DESC LIMIT 1`)
      .first<RemoteConfigRow>()
    return row === null ? undefined : toVersion(row)
  }

  /** Row [version], or undefined when there is none. */
  async at(version: number): Promise<RemoteConfigVersion | undefined> {
    const row = await this.db
      .prepare(`SELECT ${Columns} FROM ${RemoteConfigTable} WHERE version = ?`)
      .bind(version)
      .first<RemoteConfigRow>()
    return row === null ? undefined : toVersion(row)
  }

  /** Adds [data] as the newest row and gives its version. */
  async append(
    data: unknown,
    { actor, note, createdAt }: { actor: string | null; note: string | null; createdAt: number },
  ): Promise<number> {
    const result = await this.db
      .prepare(`INSERT INTO ${RemoteConfigTable} (data, actor, note, created_at) VALUES (?, ?, ?, ?)`)
      .bind(JSON.stringify(data), actor, note, createdAt)
      .run()
    return result.meta.last_row_id
  }
}

function toVersion(row: RemoteConfigRow): RemoteConfigVersion {
  return {
    version: row.version,
    data: JSON.parse(row.data) as unknown,
    actor: row.actor,
    note: row.note,
    createdAt: row.created_at,
  }
}
