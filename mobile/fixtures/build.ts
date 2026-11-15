#!/usr/bin/env bun
// Builds mobile/fixtures/shelf/tapes.db, settings.json and the two membership files. Run from anywhere: bun mobile/fixtures/build.ts
//
// The database is made from the newest Room schema in mobile/core/schemas, so it is the file Room would
// have made itself. The rows are fixed: running this twice gives the same shelf.
import { Database } from 'bun:sqlite'
import { existsSync, readdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs'
import { join, resolve } from 'node:path'

const root = resolve(import.meta.dir, '..')
const shelf = join(import.meta.dir, 'shelf')
const videos = join(shelf, 'videos')
const schemas = join(root, 'core', 'schemas', 'com.pocketvcr.feature.library.data.db.TapeDatabase')

/** `VideoRef.Kept` as `TapeMappers.kt` stores it: the class name is the discriminator. */
const KeptType = 'com.pocketvcr.core.domain.tape.VideoRef.Kept'

/**
 * A day at 12:00 UTC, in milliseconds since the epoch. The app shows a date in the device's time
 * zone, and midday is the same day in every zone from UTC-11 to UTC+11.
 */
const midday = (day: string): number => Date.parse(`${day}T12:00:00Z`)

interface FixtureTape {
  id: string
  name: string | null
  clip: string
  /** A `Sleeve` name. */
  sleeve: 'Magenta' | 'Teal' | 'Yellow' | 'InkSoft'
  recordedAt: string
  addedAt: string
  /** Null for a tape that was never played, which shows the "New" sticker. */
  lastPlayedAt: string | null
}

// Shelf order "Recently played" sorts by lastPlayedAt, or addedAt for a tape never played:
// lake, garden, birthday, roadtrip, steps, christmas.
const tapes: FixtureTape[] = [
  { id: 'tape-lake', name: 'Lake weekend', clip: 'lake.mp4', sleeve: 'Magenta', recordedAt: '2024-07-06', addedAt: '2026-11-05', lastPlayedAt: '2026-11-09' },
  { id: 'tape-birthday', name: 'Birthday party', clip: 'birthday.mp4', sleeve: 'Yellow', recordedAt: '2023-03-18', addedAt: '2026-11-04', lastPlayedAt: '2026-11-07' },
  { id: 'tape-steps', name: 'First steps', clip: 'steps.mp4', sleeve: 'Teal', recordedAt: '2022-10-02', addedAt: '2026-11-02', lastPlayedAt: '2026-11-05' },
  { id: 'tape-roadtrip', name: 'Road trip', clip: 'roadtrip.mp4', sleeve: 'InkSoft', recordedAt: '2024-08-14', addedAt: '2026-11-03', lastPlayedAt: '2026-11-06' },
  { id: 'tape-christmas', name: null, clip: 'christmas.mp4', sleeve: 'Magenta', recordedAt: '2023-12-25', addedAt: '2026-11-01', lastPlayedAt: '2026-11-02' },
  { id: 'tape-garden', name: null, clip: 'garden.mp4', sleeve: 'Teal', recordedAt: '2025-05-11', addedAt: '2026-11-08', lastPlayedAt: null },
]

/**
 * Six of the seven values `AppSettings` has, written the way its serializer writes them. The
 * seventh, `recordedDatesRead`, is left to its default: it only matters for a tape with no
 * `recordedAt`, and every tape here has one.
 */
const settings = { autoPlay: true, autoRewind: true, tapeSpeed: 'SP', wear: 0.5, tvGlass: true, shelfOrder: 'RecentlyPlayed', introSeen: true }

function newestSchema(): { version: number; entities: { tableName: string; createSql: string }[]; setupQueries: string[] } {
  const versions = readdirSync(schemas)
    .map((file) => /^(\d+)\.json$/.exec(file)?.[1])
    .filter((v): v is string => v !== undefined)
    .map(Number)
  if (versions.length === 0) throw new Error(`No schema in ${schemas}`)
  return JSON.parse(readFileSync(join(schemas, `${Math.max(...versions)}.json`), 'utf8')).database
}

function durationMillis(clip: string): number {
  const path = join(videos, clip)
  if (!existsSync(path)) throw new Error(`${path} is missing`)
  const probe = Bun.spawnSync(['ffprobe', '-v', 'error', '-show_entries', 'format=duration', '-of', 'csv=p=0', path])
  const seconds = Number(probe.stdout.toString().trim())
  if (probe.exitCode !== 0 || !Number.isFinite(seconds) || seconds <= 0) {
    throw new Error(`ffprobe could not read ${path}: ${probe.stderr.toString().trim()}`)
  }
  return Math.round(seconds * 1000)
}

const schema = newestSchema()
const path = join(shelf, 'tapes.db')
for (const ext of ['', '-wal', '-shm', '-journal']) rmSync(path + ext, { force: true })

const db = new Database(path)
try {
  for (const entity of schema.entities) db.run(entity.createSql.replaceAll('${TABLE_NAME}', entity.tableName))
  for (const query of schema.setupQueries) db.run(query)
  db.run(`PRAGMA user_version = ${schema.version}`)
  const insert = db.prepare(
    'INSERT INTO tape (id, name, video, durationMillis, addedAt, look, lastPlayedAt, sleeve, recordedAt, ejectedRewound) ' +
      'VALUES (?, ?, ?, ?, ?, NULL, ?, ?, ?, 1)',
  )
  db.transaction(() => {
    for (const tape of tapes) {
      insert.run(
        tape.id,
        tape.name,
        JSON.stringify({ type: KeptType, name: tape.clip }),
        durationMillis(tape.clip),
        midday(tape.addedAt),
        tape.lastPlayedAt === null ? null : midday(tape.lastPlayedAt),
        tape.sleeve,
        midday(tape.recordedAt),
      )
    }
  })()
} finally {
  db.close()
}

writeFileSync(join(shelf, 'settings.json'), JSON.stringify(settings))

// The shelf belongs to a member, so the flows are not stopped by a gate. A release build keeps the
// stored standing, since it has no store to contradict it. A debug build asks the Test Store, which
// answers that nothing was bought, so there the development override is what holds.
const member = { isMember: true, memberSince: '2026-11-14' }
writeFileSync(join(shelf, 'membership.json'), JSON.stringify(member))
writeFileSync(join(shelf, 'membership_override.json'), JSON.stringify({ standing: member }))
console.log(`shelf: ${tapes.length} tapes, schema version ${schema.version}`)
