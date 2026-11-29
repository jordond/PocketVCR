import {
  type AdminAuditEvent,
  AdminAuditTable,
  ExperimentKeysQuery,
  RemoteConfigTable,
  UnknownAdminActor,
} from '@pocketvcr/shared'

/**
 * One published document, as `history` lists it. `data` is as written, so parse it before reading.
 */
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
 * Stores every published document in D1's `remote_config` table
 * (`migrations/0001_remote_config.sql`). The table is append-only, with one row per publish or
 * rollback. It is the source of truth for what is published, and KV copies it. Nothing serves from
 * it, so nothing caches it: every read here is a fresh query.
 *
 * Documents come back as written and unparsed. The single check belongs on the merged result of a
 * publish, so a row an older, looser check let through cannot block the publish that fixes it.
 */
export class D1RemoteConfigHistoryRepo {
  constructor(private readonly db: D1Database) {}

  /**
   * Returns the newest `limit` rows, newest first. With `before`, returns only rows
   * older than that version.
   */
  async history(limit: number, before?: number): Promise<RemoteConfigVersion[]> {
    const statement =
      before === undefined
        ? this.db.prepare(`SELECT ${Columns} FROM ${RemoteConfigTable} ORDER BY version DESC LIMIT ?`).bind(limit)
        : this.db
            .prepare(`SELECT ${Columns} FROM ${RemoteConfigTable} WHERE version < ? ORDER BY version DESC LIMIT ?`)
            .bind(before, limit)
    const { results } = await statement.all<RemoteConfigRow>()
    return results.map(toVersion)
  }

  /**
   * Returns the newest row, or undefined when nothing has been published.
   */
  async latest(): Promise<RemoteConfigVersion | undefined> {
    const row = await this.db
      .prepare(`SELECT ${Columns} FROM ${RemoteConfigTable} ORDER BY version DESC LIMIT 1`)
      .first<RemoteConfigRow>()
    return row === null ? undefined : toVersion(row)
  }

  /**
   * Returns the distinct experiment keys of every row, in one query (`ExperimentKeysQuery`).
   */
  async experimentKeys(): Promise<string[]> {
    const { results } = await this.db.prepare(ExperimentKeysQuery).all<{ key: string }>()
    return results.map(({ key }) => key)
  }

  /**
   * Looks up experiment `key` across the history. Returns when the first version that carried it
   * was published, and the experiment as the newest such version holds it, unparsed. Returns
   * undefined when no version ever carried it. Runs one query, guarded like `ExperimentKeysQuery`
   * against a row or an entry of any shape.
   */
  async experimentSpan(key: string): Promise<{ firstPublishedAt: number; experiment: unknown } | undefined> {
    const row = await this.db
      .prepare(
        `SELECT e.value AS experiment, min(r.created_at) OVER () AS first FROM ${RemoteConfigTable} AS r, ` +
          `json_each(CASE WHEN json_valid(r.data) AND json_type(r.data, '$.experiments') = 'array' ` +
          `THEN json_extract(r.data, '$.experiments') ELSE '[]' END) AS e ` +
          `WHERE e.type = 'object' AND (CASE WHEN e.type = 'object' THEN json_extract(e.value, '$.key') END) = ? ` +
          `ORDER BY r.version DESC LIMIT 1`,
      )
      .bind(key)
      .first<{ experiment: string; first: number }>()
    if (row === null) return undefined
    return { firstPublishedAt: row.first, experiment: JSON.parse(row.experiment) as unknown }
  }

  async at(version: number): Promise<RemoteConfigVersion | undefined> {
    const row = await this.db
      .prepare(`SELECT ${Columns} FROM ${RemoteConfigTable} WHERE version = ?`)
      .bind(version)
      .first<RemoteConfigRow>()
    return row === null ? undefined : toVersion(row)
  }

  /**
   * Adds `data` as version `base + 1`, with its audit log row (`eventType`), only while `base` is
   * still the newest version (0 for none). Returns the new version, or null when another version
   * was appended since `base` was read, in which case neither row is written.
   *
   * Runs as one D1 batch, which is one transaction. Both statements carry the same condition,
   * evaluated on the same table. The audit row goes first and does not touch `remote_config`, so
   * both see the same newest version and both land or neither does, without either reading the
   * other's result. The version is written explicitly, so the audit row names it without asking
   * the table afterwards.
   */
  async appendIfNewest(
    data: unknown,
    { actor, note, createdAt }: { actor: string | null; note: string | null; createdAt: number },
    { eventType, base }: { eventType: AdminAuditEvent; base: number },
  ): Promise<number | null> {
    const newest = `(SELECT coalesce(max(version), 0) FROM ${RemoteConfigTable})`
    const version = base + 1
    const record = this.db
      .prepare(
        `INSERT INTO ${AdminAuditTable} (at, actor, event_type, subject_id, data) ` +
          `SELECT ?, ?, ?, ?, json_object('version', ?, 'note', ?) WHERE ${newest} = ?`,
      )
      .bind(createdAt, actor ?? UnknownAdminActor, eventType, RemoteConfigTable, version, note, base)
    const append = this.db
      .prepare(
        `INSERT INTO ${RemoteConfigTable} (version, data, actor, note, created_at) ` +
          `SELECT ?, ?, ?, ?, ? WHERE ${newest} = ? RETURNING version`,
      )
      .bind(version, JSON.stringify(data), actor, note, createdAt, base)
    const [, appended] = await this.db.batch<{ version: number }>([record, append])
    return appended?.results[0]?.version ?? null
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
