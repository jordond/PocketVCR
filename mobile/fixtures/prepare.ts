#!/usr/bin/env bun
// kit runs this on the staged copy of a fixture before it is loaded, with the copy as the working
// directory and KIT_FIXTURE, KIT_FIXTURE_DIR, KIT_PLATFORM and KIT_ROOT set.
//
// The fixture stores each video as VideoRef.Kept, which is what iOS plays. Android has nothing that
// opens a Kept video, so there each one becomes a VideoRef.File at the place kit copies the clip to.
import { Database } from 'bun:sqlite'
import { existsSync } from 'node:fs'
import { join } from 'node:path'

const AndroidVideos = '/data/user/0/com.pocketvcr/files/videos/'
const KeptSuffix = '.VideoRef.Kept'

// No fallback to the working directory: run by hand in mobile/fixtures/shelf, that would rewrite the
// committed database.
const dir = process.env.KIT_FIXTURE_DIR
if (!dir) {
  console.error('prepare.ts: KIT_FIXTURE_DIR is not set. kit runs this script when it loads a fixture; it is not run by hand.')
  process.exit(1)
}
const path = join(dir, 'tapes.db')
if (process.env.KIT_PLATFORM !== 'android' || !existsSync(path)) process.exit(0)

const db = new Database(path)
try {
  const rows = db.query('SELECT id, video FROM tape').all() as { id: string; video: string }[]
  const update = db.prepare('UPDATE tape SET video = ? WHERE id = ?')
  db.transaction(() => {
    for (const row of rows) {
      const video = JSON.parse(row.video) as { type: string; name?: string }
      if (!video.type.endsWith(KeptSuffix) || video.name === undefined) continue
      const type = video.type.slice(0, -'Kept'.length) + 'File'
      update.run(JSON.stringify({ type, path: AndroidVideos + video.name }), row.id)
    }
  })()
  db.run('PRAGMA wal_checkpoint(TRUNCATE)')
} finally {
  db.close()
}
