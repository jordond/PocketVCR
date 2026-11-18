#!/usr/bin/env bun
// Builds tapes.db, settings.json and the two membership files of the `shelf` and `mixtape` fixtures. Run from anywhere: bun mobile/fixtures/build.ts
//
// The database is made from the newest Room schema in mobile/core/schemas, so it is the file Room would
// have made itself. The rows are fixed: running this twice gives the same shelf.
import { Database } from 'bun:sqlite'
import { existsSync, readdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs'
import { join, resolve } from 'node:path'

const root = resolve(import.meta.dir, '..')
const schemas = join(root, 'core', 'schemas', 'com.pocketvcr.feature.library.data.db.TapeDatabase')

/** `VideoRef.Kept` as `TapeMappers.kt` stores it in a part's `video` column: the class name is the discriminator. */
const KeptType = 'com.pocketvcr.core.domain.tape.VideoRef.Kept'

/** A trim is stored on the app's 30 fps grid, a whole number of frames. */
const onGrid = (millis: number): boolean => (millis * 30) % 1000 === 0

/**
 * A day at 12:00 UTC, in milliseconds since the epoch. The app shows a date in the device's time
 * zone, and midday is the same day in every zone from UTC-11 to UTC+11.
 */
const midday = (day: string): number => Date.parse(`${day}T12:00:00Z`)

interface FixturePart {
  clip: string
  /** The in and out points in milliseconds, on the app's 30 fps grid. Null is the start and the end of the clip. */
  from?: number
  to?: number
}

interface FixtureTape {
  id: string
  name: string | null
  /** The videos in the order they play. The tape's frame is the first one's shape. */
  parts: FixturePart[]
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
  { id: 'tape-lake', name: 'Lake weekend', parts: [{ clip: 'lake.mp4' }], sleeve: 'Magenta', recordedAt: '2024-07-06', addedAt: '2026-11-05', lastPlayedAt: '2026-11-09' },
  { id: 'tape-birthday', name: 'Birthday party', parts: [{ clip: 'birthday.mp4' }], sleeve: 'Yellow', recordedAt: '2023-03-18', addedAt: '2026-11-04', lastPlayedAt: '2026-11-07' },
  { id: 'tape-steps', name: 'First steps', parts: [{ clip: 'steps.mp4' }], sleeve: 'Teal', recordedAt: '2022-10-02', addedAt: '2026-11-02', lastPlayedAt: '2026-11-05' },
  { id: 'tape-roadtrip', name: 'Road trip', parts: [{ clip: 'roadtrip.mp4' }], sleeve: 'InkSoft', recordedAt: '2024-08-14', addedAt: '2026-11-03', lastPlayedAt: '2026-11-06' },
  { id: 'tape-christmas', name: null, parts: [{ clip: 'christmas.mp4' }], sleeve: 'Magenta', recordedAt: '2023-12-25', addedAt: '2026-11-01', lastPlayedAt: '2026-11-02' },
  { id: 'tape-garden', name: null, parts: [{ clip: 'garden.mp4' }], sleeve: 'Teal', recordedAt: '2025-05-11', addedAt: '2026-11-08', lastPlayedAt: null },
]

// A tape of three videos of three shapes, one of them trimmed, all stored not ready: the tape the grid, the
// contents list, the trim screen and the deck's list are tried on. The app makes the copies a tape of
// several plays from on its first launch, since a copy is found by the video's size and modified time on the device.
const mixtapes: FixtureTape[] = [
  {
    id: 'tape-camping',
    name: 'Camping trip',
    parts: [{ clip: 'wide.mp4' }, { clip: 'tall.mp4' }, { clip: 'garden.mp4', from: 2000, to: 7000 }],
    sleeve: 'Magenta',
    recordedAt: '2024-07-06',
    addedAt: '2026-11-05',
    lastPlayedAt: null,
  },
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

/** What the app reads of a clip when it is added: its length, and the shape of its picture as `width:height`. */
function probe(videos: string, clip: string): { durationMillis: number; frame: string; width: number; height: number } {
  const path = join(videos, clip)
  if (!existsSync(path)) throw new Error(`${path} is missing`)
  const result = Bun.spawnSync([
    'ffprobe', '-v', 'error', '-select_streams', 'v:0',
    '-show_entries', 'stream=width,height:format=duration', '-of', 'json', path,
  ])
  if (result.exitCode !== 0) throw new Error(`ffprobe could not read ${path}: ${result.stderr.toString().trim()}`)
  const found = JSON.parse(result.stdout.toString()) as {
    streams?: { width?: number; height?: number }[]
    format?: { duration?: string }
  }
  const seconds = Number(found.format?.duration)
  const { width, height } = found.streams?.[0] ?? {}
  if (!Number.isFinite(seconds) || seconds <= 0 || !width || !height) throw new Error(`ffprobe found no video in ${path}`)
  return { durationMillis: Math.round(seconds * 1000), frame: `${width}:${height}`, width, height }
}

const schema = newestSchema()

const partId = (tape: FixtureTape, position: number): string =>
  tape.parts.length === 1 ? `${tape.id}-part` : `${tape.id}-part-${position}`

/**
 * `labelled` says the fixture ships its tapes' label pictures. Each tape then stores what its
 * picture was taken from, its first video at its in point, as the app does when it makes one.
 * Without it the two columns are null, which is a tape with no picture yet.
 */
function buildDatabase(dir: string, fixtureTapes: FixtureTape[], labelled: boolean) {
  const videos = join(dir, 'videos')
  const path = join(dir, 'tapes.db')
  for (const ext of ['', '-wal', '-shm', '-journal']) rmSync(path + ext, { force: true })

  const db = new Database(path)
  try {
    for (const entity of schema.entities) db.run(entity.createSql.replaceAll('${TABLE_NAME}', entity.tableName))
    for (const query of schema.setupQueries) db.run(query)
    db.run(`PRAGMA user_version = ${schema.version}`)
    const insertTape = db.prepare(
      // Each frame is read from its clip, so none is provisional.
      'INSERT INTO tape (id, name, frame, addedAt, look, lastPlayedAt, sleeve, recordedAt, sleeveStyle, stickers, labelPart, labelFromMs, frameProvisional) ' +
        "VALUES (?, ?, ?, ?, NULL, ?, ?, ?, 'Plain', NULL, ?, ?, 0)",
    )
    const insertPart = db.prepare(
      'INSERT INTO tape_part (id, tapeId, position, video, sourceLengthMillis, fromMillis, toMillis, recordedAt, ready, widthPx, heightPx) ' +
        'VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)',
    )
    db.transaction(() => {
      for (const tape of fixtureTapes) {
        const clips = tape.parts.map((part) => ({ part, ...probe(videos, part.clip) }))
        insertTape.run(
          tape.id,
          tape.name,
          clips[0].frame,
          midday(tape.addedAt),
          tape.lastPlayedAt === null ? null : midday(tape.lastPlayedAt),
          tape.sleeve,
          midday(tape.recordedAt),
          labelled ? partId(tape, 0) : null,
          labelled ? (tape.parts[0].from ?? 0) : null,
        )
        clips.forEach((clip, position) => {
          const { from = null, to = null } = clip.part
          // A video that plays from a copy is added and not yet prepared, since a fixture ships no copies.
          const ready = tape.parts.length === 1 && from === null && to === null
          for (const at of [from, to]) {
            if (at !== null && !onGrid(at)) throw new Error(`${clip.part.clip}: ${at} ms is not on the 30 fps grid`)
          }
          insertPart.run(
            partId(tape, position),
            tape.id,
            position,
            JSON.stringify({ type: KeptType, name: clip.part.clip }),
            clip.durationMillis,
            from,
            to,
            midday(tape.recordedAt),
            ready ? 1 : 0,
            clip.width,
            clip.height,
          )
        })
      }
    })()
  } finally {
    db.close()
  }
}

function buildFixture(name: string, fixtureTapes: FixtureTape[], labelled: boolean) {
  const dir = join(import.meta.dir, name)
  if (labelled) {
    for (const tape of fixtureTapes) {
      const picture = join(dir, 'labels', `${tape.id}.jpg`)
      if (!existsSync(picture)) throw new Error(`${picture} is missing`)
    }
  }
  buildDatabase(dir, fixtureTapes, labelled)
  writeFileSync(join(dir, 'settings.json'), JSON.stringify(settings))
  // The shelf belongs to a member, so the flows are not stopped by a gate. A release build keeps the
  // stored standing, since it has no store to contradict it. A debug build asks the Test Store, which
  // answers that nothing was bought, so there the development override is what holds.
  const member = { isMember: true, memberSince: '2026-11-14' }
  writeFileSync(join(dir, 'membership.json'), JSON.stringify(member))
  writeFileSync(join(dir, 'membership_override.json'), JSON.stringify({ standing: member }))
  const parts = fixtureTapes.reduce((sum, tape) => sum + tape.parts.length, 0)
  console.log(`${name}: ${fixtureTapes.length} tapes, ${parts} videos, schema version ${schema.version}`)
}

buildFixture('shelf', tapes, true)
buildFixture('mixtape', mixtapes, false)
