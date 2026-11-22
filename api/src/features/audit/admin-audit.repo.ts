import { type AdminAuditEntry, AdminAuditTable } from '@pocketvcr/shared'

type AdminAuditRow = { id: number; at: number; actor: string; event_type: string; subject_id: string; data: string }

/**
 * The audit log, D1's `admin_audit` table (`migrations/0002_admin_audit.sql`): append-only, one row a
 * change an operator made. The rows are written with the change they record, in its batch
 * (`D1RemoteConfigHistoryRepo.append`); this only reads them.
 */
export class AdminAuditRepo {
  constructor(private readonly db: D1Database) {}

  /** The newest [limit] rows, newest first. */
  async list(limit: number): Promise<AdminAuditEntry[]> {
    const { results } = await this.db
      .prepare(`SELECT id, at, actor, event_type, subject_id, data FROM ${AdminAuditTable} ORDER BY id DESC LIMIT ?`)
      .bind(limit)
      .all<AdminAuditRow>()
    return results.map((row) => ({
      id: row.id,
      at: row.at,
      actor: row.actor,
      eventType: row.event_type,
      subjectId: row.subject_id,
      data: parseData(row.data),
    }))
  }
}

/** A row's `data` as JSON, or the text itself when a row written by hand holds something else. */
function parseData(text: string): unknown {
  try {
    return JSON.parse(text) as unknown
  } catch {
    return text
  }
}
