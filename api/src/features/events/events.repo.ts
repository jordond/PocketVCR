import { CoarseTimeEvents, EventLimits, type ReadBatch, type ReadEvent } from '@pocketvcr/shared'

/**
 * The table of `migrations-analytics/0001_event.sql`.
 */
export const EventTable = 'event'

const Hour = 60 * 60 * 1000
const Day = 24 * Hour

/**
 * How many rows one statement of the prune deletes, so no single write holds the database long.
 */
const PruneChunk = 5000
/**
 * The most statements one run of the prune makes. What is left goes the next day.
 */
const PruneRounds = 20

const toHour = (ms: number): number => Math.floor(ms / Hour) * Hour

/**
 * The usage counts in D1 `pocketvcr-analytics` (docs/api.md, "Usage counts"). It writes what the
 * route read, erases an analytics ID's rows and prunes old ones. The dashboard's metrics read the
 * table themselves (`features/analytics/`).
 */
export class EventsRepo {
  constructor(private readonly db: D1Database) {}

  /**
   * Stores `events` of one batch in one D1 batch, and answers how many were new. An event id already
   * stored is left as it is, so a batch whose answer was lost costs nothing sent again.
   *
   * No more than `EventLimits.perInstallPerDay` are stored for one analytics ID in 24 hours: past
   * that the rest are dropped, since no real install comes near it.
   *
   * The two purchase events are stored with both times at the start of their hour, so a purchase
   * here cannot be matched with one at RevenueCat by its time.
   */
  async store(batch: ReadBatch['batch'], events: ReadEvent[], now: number): Promise<number> {
    if (events.length === 0) return 0
    const room = EventLimits.perInstallPerDay - (await this.storedSince(batch.install, now - Day))
    const kept = events.slice(0, Math.max(room, 0))
    if (kept.length === 0) return 0
    const insert = this.db.prepare(
      `INSERT OR IGNORE INTO ${EventTable}
         (id, name, install, session, ts, received_at, platform, version, build, os, model, language, form, standing, debug, props)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
    )
    const results = await this.db.batch(
      kept.map((event) => {
        const coarse = CoarseTimeEvents.includes(event.name)
        return insert.bind(
          event.id,
          event.name,
          batch.install,
          event.session,
          coarse ? toHour(event.ts) : event.ts,
          coarse ? toHour(now) : now,
          batch.platform,
          batch.version,
          batch.build,
          batch.os,
          batch.model,
          batch.language,
          batch.form,
          event.standing,
          batch.debug ? 1 : 0,
          JSON.stringify(event.props),
        )
      }),
    )
    return results.reduce((sum, result) => sum + (result.meta.changes ?? 0), 0)
  }

  /**
   * How many rows `install` has that were received at or after `since`. A row's device time is at
   * most `EventLimits.maxAgeMs` before its receipt, and an hour more for a purchase, whose time is
   * moved to the start of its hour, so the bound on `ts` drops no row the count wants. It lets the
   * `(install, ts)` index limit the scan to those days rather than every row the ID ever sent. The
   * count is exact only while `maxAgeMs` does not shrink: lowering it undercounts, for one day, the
   * rows received under the older and longer age.
   */
  private async storedSince(install: string, since: number): Promise<number> {
    const row = await this.db
      .prepare(`SELECT COUNT(*) AS stored FROM ${EventTable} WHERE install = ? AND ts >= ? AND received_at >= ?`)
      .bind(install, since - EventLimits.maxAgeMs - Hour, since)
      .first<{ stored: number }>()
    return row?.stored ?? 0
  }

  async erase(install: string): Promise<number> {
    const result = await this.db.prepare(`DELETE FROM ${EventTable} WHERE install = ?`).bind(install).run()
    return result.meta.changes ?? 0
  }

  /**
   * Deletes the rows whose device time is more than `EventLimits.retentionMs` before `now`, a chunk
   * at a time, and answers how many went.
   */
  async prune(now: number): Promise<number> {
    const before = now - EventLimits.retentionMs
    let pruned = 0
    for (let round = 0; round < PruneRounds; round++) {
      const result = await this.db
        .prepare(`DELETE FROM ${EventTable} WHERE id IN (SELECT id FROM ${EventTable} WHERE ts < ? LIMIT ?)`)
        .bind(before, PruneChunk)
        .run()
      const changes = result.meta.changes ?? 0
      pruned += changes
      if (changes < PruneChunk) break
    }
    return pruned
  }
}
