// `kit og` writes the site's Open Graph image, site/public/og.png, from brand/og.html.
// `kit shots pages` does the rendering: it serves the repo over local http (headless Chrome drops
// @font-face fetches on file://) and screenshots the `og` page in shots.pages at twice its size.
import { defineCommand, ExitCode, KitError } from '@jordond/kit'
import { copyFile, mkdtemp, rm } from 'node:fs/promises'
import os from 'node:os'
import path from 'node:path'

const PAGE = 'og'
const RENDERED = 'og-2400x1260.png'
const OUT = 'site/public/og.png'
const SIZE = '1200x630'

async function run(cmd: readonly string[], cwd: string): Promise<void> {
  const proc = Bun.spawn([...cmd], { cwd, stdin: 'ignore', stdout: 'ignore', stderr: 'pipe' })
  const stderr = await new Response(proc.stderr).text()
  const code = await proc.exited
  if (code !== 0) throw new Error(`${path.basename(cmd[0] ?? '')} exited with ${code}: ${stderr.trim()}`)
}

/** Renders the image and copies it into `root`; with `dryRun` it renders and copies nothing. */
async function generate(root: string, dryRun: boolean): Promise<number> {
  if (Bun.which('magick') === null) {
    throw new KitError('kit og needs magick on PATH', 'brew install imagemagick', ExitCode.precondition)
  }
  const kit = process.argv[1]
  if (kit === undefined) throw new Error('cannot find the running kit')

  const tmp = await mkdtemp(path.join(os.tmpdir(), 'pocketvcr-og-'))
  try {
    await run([process.execPath, '--no-env-file', kit, 'shots', 'pages', PAGE, '--out', tmp, '--quiet'], root)
    const staged = path.join(tmp, 'og.png')
    // The art is flat colour, so 256 colours without dithering loses only the smoothing of a few
    // edges and keeps the file far under what a full-colour PNG weighs. The date chunks go, so a
    // run that changes nothing leaves no diff.
    await run(
      [
        'magick',
        path.join(tmp, RENDERED),
        ...['-filter', 'Lanczos', '-resize', `${SIZE}!`],
        ...['+dither', '-colors', '256'],
        ...['-strip', '-define', 'png:exclude-chunks=date,time'],
        `PNG8:${staged}`,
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
  description: "Write the site's Open Graph image from brand/og.html",
  group: 'Develop',
  examples: 'kit og\nkit og --dry-run   # render it, write nothing',
  async run(ctx) {
    if (ctx.root === undefined) throw new KitError('No kit.config.ts found', 'Run `kit og` inside the repo', ExitCode.config)
    const bytes = await generate(ctx.root, ctx.flags.dryRun)
    if (ctx.flags.json) {
      process.stdout.write(`${JSON.stringify({ file: OUT, bytes, written: !ctx.flags.dryRun })}\n`)
      return
    }
    const verb = ctx.flags.dryRun ? 'would write' : 'wrote'
    ctx.log.success(`${verb} ${OUT} (${Math.round(bytes / 1024)} KB)`)
  },
})
