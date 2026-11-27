// `kit feature` writes the Play Store feature graphic from brand/feature.html, into the Play listing.
// `kit shots pages` does the rendering: it serves the repo over local http (headless Chrome drops
// @font-face fetches on file://) and screenshots the `feature` page in shots.pages at twice its size.
import { defineCommand, ExitCode, KitError } from '@jordond/kit'
import { copyFile, mkdtemp, rm } from 'node:fs/promises'
import os from 'node:os'
import path from 'node:path'

const PAGE = 'feature'
const RENDERED = 'feature-2048x1000.png'
const OUT = 'mobile/fastlane/metadata/android/en-US/images/featureGraphic.png'
const SIZE = '1024x500'

async function run(cmd: readonly string[], cwd: string): Promise<void> {
  const proc = Bun.spawn([...cmd], { cwd, stdin: 'ignore', stdout: 'ignore', stderr: 'pipe' })
  const stderr = await new Response(proc.stderr).text()
  const code = await proc.exited
  if (code !== 0) throw new Error(`${path.basename(cmd[0] ?? '')} exited with ${code}: ${stderr.trim()}`)
}

/** Renders the image and copies it into `root`; with `dryRun` it renders and copies nothing. */
async function generate(root: string, dryRun: boolean): Promise<number> {
  if (Bun.which('magick') === null) {
    throw new KitError('kit feature needs magick on PATH', 'brew install imagemagick', ExitCode.precondition)
  }
  const kit = process.argv[1]
  if (kit === undefined) throw new Error('cannot find the running kit')

  const tmp = await mkdtemp(path.join(os.tmpdir(), 'pocketvcr-feature-'))
  try {
    await run([process.execPath, '--no-env-file', kit, 'shots', 'pages', PAGE, '--out', tmp, '--quiet'], root)
    const staged = path.join(tmp, 'featureGraphic.png')
    // Play asks for a JPEG or a 24-bit PNG with no alpha, so this is a full-colour PNG with the alpha
    // channel dropped, not the 256-colour one `kit og` writes. The date chunks go, so a run that
    // changes nothing leaves no diff.
    await run(
      [
        'magick',
        path.join(tmp, RENDERED),
        ...['-filter', 'Lanczos', '-resize', `${SIZE}!`],
        ...['-alpha', 'off'],
        ...['-strip', '-define', 'png:exclude-chunks=date,time'],
        `PNG24:${staged}`,
      ],
      root,
    )
    if (!dryRun) await copyFile(staged, path.join(root, OUT))
    return Bun.file(staged).size
  } finally {
    await rm(tmp, { recursive: true, force: true })
  }
}

export default defineCommand({
  description: "Write the Play Store feature graphic from brand/feature.html",
  group: 'Develop',
  examples: 'kit feature\nkit feature --dry-run   # render it, write nothing',
  async run(ctx) {
    if (ctx.root === undefined) throw new KitError('No kit.config.ts found', 'Run `kit feature` inside the repo', ExitCode.config)
    const bytes = await generate(ctx.root, ctx.flags.dryRun)
    if (ctx.flags.json) {
      process.stdout.write(`${JSON.stringify({ file: OUT, bytes, written: !ctx.flags.dryRun })}\n`)
      return
    }
    const verb = ctx.flags.dryRun ? 'would write' : 'wrote'
    ctx.log.success(`${verb} ${OUT} (${Math.round(bytes / 1024)} KB)`)
  },
})
