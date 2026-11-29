import { type AdminAuditEntry, AdminAuditTable } from '@pocketvcr/shared'
import { parseJsonOr } from '../../lib/json'

type AdminAuditRow = { id: number; at: number; actor: string; event_type: string; subject_id: string; data: string }

/**
 * Reads the audit log, D1's `admin_audit` table (`migrations/0002_admin_audit.sql`). The table is
 * append-only, with one row per change an operator made. Rows are written with the change they
 * record, in its batch (`D1RemoteConfigHistoryRepo.appendIfNewest`). This class only reads them.
 */
export class AdminAuditRepo {
  constructor(private readonly db: D1Database) {}

  /**
   * Returns the newest `limit` rows, newest first. With `before`, returns only
   * rows older than that id.
   */
  async list(limit: number, before?: number): Promise<AdminAuditEntry[]> {
    const columns = 'id, at, actor, event_type, subject_id, data'
    const statement =
      before === undefined
        ? this.db.prepare(`SELECT ${columns} FROM ${AdminAuditTable} ORDER BY id DESC LIMIT ?`).bind(limit)
        : this.db
            .prepare(`SELECT ${columns} FROM ${AdminAuditTable} WHERE id < ? ORDER BY id DESC LIMIT ?`)
            .bind(before, limit)
    const { results } = await statement.all<AdminAuditRow>()
    return results.map((row) => ({
      id: row.id,
      at: row.at,
      actor: row.actor,
      eventType: row.event_type,
      subjectId: row.subject_id,
      // A row written by hand may hold something that is not JSON. It is answered as its text.
      data: parseJsonOr(row.data, row.data),
    }))
  }
}
