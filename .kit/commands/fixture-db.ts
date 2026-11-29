// `kit fixture-db` rebuilds the app-state fixtures `kit fixture` and the Maestro suites install: each
// fixture's tapes.db, settings.json and membership files under mobile/fixtures, from the rows in
// mobile/fixtures/build.ts and the newest Room schema (mobile/fixtures/README.md). The script is
// the implementation. This runs it with the tools it needs checked first. Not `kit fixtures`: kit
// has a built-in `fixture`.
import { defineCommand, ExitCode, KitError, run, runQuiet } from '@jordond/kit'
import path from 'node:path'
import { requireRoot } from './_lib/root'
import { FFMPEG, requireTools } from './_lib/run'

const SCRIPT = 'mobile/fixtures/build.ts'

export default defineCommand({
  description: 'Rebuild the tapes.db, settings and membership files of the fixtures in mobile/fixtures',
  group: 'Develop',
  examples: 'kit fixture-db\nkit fixture-db --dry-run   # say what it would run, write nothing',
  async run(ctx) {
    const root = requireRoot(ctx, 'kit fixture-db')
    requireTools('kit fixture-db', [{ ...FFMPEG, name: 'ffprobe' }])
    const cmd = [process.execPath, path.join(root, SCRIPT)]
    if (ctx.flags.dryRun) {
      if (ctx.flags.json) process.stdout.write(`${JSON.stringify({ script: SCRIPT, written: false })}\n`)
      else ctx.log.info(`would run ${SCRIPT}, which rewrites every fixture's database, settings and membership files`)
      return
    }
    if (ctx.flags.json) {
      const { code, output } = await runQuiet(cmd, { cwd: root })
      if (code !== 0) throw new KitError(`${SCRIPT} exited with ${code}`, output.trim(), ExitCode.failed)
      const lines = output.split('\n').filter((line) => line.trim() !== '')
      process.stdout.write(`${JSON.stringify({ script: SCRIPT, written: true, fixtures: lines })}\n`)
      return
    }
    const code = await run(cmd, { cwd: root })
    if (code !== 0) throw new KitError(`${SCRIPT} exited with ${code}`, undefined, ExitCode.failed)
    ctx.log.success('rebuilt the fixtures in mobile/fixtures')
  },
})
