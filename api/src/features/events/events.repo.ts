import { CoarseTimeEvents, EventLimits, type ReadBatch, type ReadEvent } from '@pocketvcr/shared'

/**
 * Table created by `migrations-analytics/0001_event.sql`.
 */
export const EventTable = 'event'

const Hour = 60 * 60 * 1000
const Day = 24 * Hour

/**
 * Rows one prune statement deletes, so no single write holds the database long.
 */
const PruneChunk = 5000
/**
 * Maximum statements in one prune run. The rest waits for the next day.
 */
const PruneRounds = 20

const toHour = (ms: number): number => Math.floor(ms / Hour) * Hour

/**
 * Stores the usage counts in D1 `pocketvcr-analytics`. Writes what the route read, erases an
 * analytics ID's rows and prunes old ones. The dashboard's metrics read the table themselves
 * (`features/analytics/`).
 */
export class EventsRepo {
  constructor(private readonly db: D1Database) {}

  /**
   * Stores `events` of one batch in one D1 batch, and returns how many were new. An event id
   * already stored is left alone, so resending a batch whose answer was lost costs nothing.
   *
   * Stores at most `EventLimits.perInstallPerDay` events for one analytics ID in 24 hours and drops
   * the rest, since no real install comes near that.
   *
   * Stores the two purchase events with both times at the start of their hour, so a purchase here
   * cannot be matched by time with one at RevenueCat.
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
   * Counts the rows `install` has that were received at or after `since`. A row's device time is at
   * most `EventLimits.maxAgeMs` before its receipt, plus an hour for a purchase, whose time is
   * moved to the start of its hour, so the bound on `ts` drops no row the count needs. The bound
   * lets the `(install, ts)` index limit the scan to those days instead of every row the ID ever
   * sent. The count is exact only while `maxAgeMs` does not shrink: lowering it undercounts, for
   * one day, the rows received under the older, longer age.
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
   * at a time, and returns how many it deleted.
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
