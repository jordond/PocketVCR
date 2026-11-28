// `kit creative` writes the App Store's product page header and search results artwork, which App
// Store Connect shows on iOS 27 and later, from brand/creative/header.html and search.html.
// `kit shots pages` does the rendering: it serves the repo over local http (headless Chrome drops
// @font-face fetches on file://) and screenshots the `header` and `search` pages in shots.pages at
// Apple's sizes. fastlane does not upload these: they go in by hand, in the version's Header and
// Search Results tab or the Asset Library.
import { defineCommand, ExitCode, KitError } from '@jordond/kit'
import { copyFile, mkdtemp, rm } from 'node:fs/promises'
import os from 'node:os'
import path from 'node:path'

const OUT_DIR = 'brand/creative'
const ASSETS = [
  { page: 'header', file: 'header-3840x1646.png', size: '3840x1646' },
  { page: 'search', file: 'search-results-3840x2560.png', size: '3840x2560' },
] as const

async function run(cmd: readonly string[], cwd: string): Promise<string> {
  const proc = Bun.spawn([...cmd], { cwd, stdin: 'ignore', stdout: 'pipe', stderr: 'pipe' })
  const [stdout, stderr] = await Promise.all([new Response(proc.stdout).text(), new Response(proc.stderr).text()])
  const code = await proc.exited
  if (code !== 0) throw new Error(`${path.basename(cmd[0] ?? '')} exited with ${code}: ${stderr.trim()}`)
  return stdout
}

/** Renders both images and copies them into `root`; with `dryRun` it renders and copies nothing. */
async function generate(root: string, dryRun: boolean): Promise<{ file: string; bytes: number }[]> {
  if (Bun.which('magick') === null) {
    throw new KitError('kit creative needs magick on PATH', 'brew install imagemagick', ExitCode.precondition)
  }
  const kit = process.argv[1]
  if (kit === undefined) throw new Error('cannot find the running kit')

  const tmp = await mkdtemp(path.join(os.tmpdir(), 'pocketvcr-creative-'))
  try {
    const written: { file: string; bytes: number }[] = []
    for (const { page, file, size } of ASSETS) {
      await run([process.execPath, '--no-env-file', kit, 'shots', 'pages', page, '--out', tmp, '--quiet'], root)
      const staged = path.join(tmp, file)
      // App Store Connect refuses any alpha channel, even a fully opaque one, so this is a 24-bit
      // PNG with the channel dropped. The date chunks go, so a run that changes nothing leaves no diff.
      await run(
        [
          'magick',
          path.join(tmp, `${page}-${size}.png`),
          ...['-alpha', 'off', '-colorspace', 'sRGB'],
          ...['-strip', '-define', 'png:exclude-chunks=date,time'],
          `PNG24:${staged}`,
        ],
        root,
      )
      const made = (await run(['magick', 'identify', '-format', '%wx%h', staged], root)).trim()
      if (made !== size) throw new Error(`${file} came out ${made}, and App Store Connect wants exactly ${size}`)
      if (!dryRun) await copyFile(staged, path.join(root, OUT_DIR, file))
      written.push({ file: `${OUT_DIR}/${file}`, bytes: Bun.file(staged).size })
    }
    return written
  } finally {
    await rm(tmp, { recursive: true, force: true })
  }
}

export default defineCommand({
  description: "Write the App Store's header and search results artwork from brand/creative",
  group: 'Develop',
  examples: 'kit creative\nkit creative --dry-run   # render them, write nothing',
  async run(ctx) {
    if (ctx.root === undefined) throw new KitError('No kit.config.ts found', 'Run `kit creative` inside the repo', ExitCode.config)
    const files = await generate(ctx.root, ctx.flags.dryRun)
    if (ctx.flags.json) {
      process.stdout.write(`${JSON.stringify({ files, written: !ctx.flags.dryRun })}\n`)
      return
    }
    const verb = ctx.flags.dryRun ? 'would write' : 'wrote'
    for (const { file, bytes } of files) ctx.log.success(`${verb} ${file} (${Math.round(bytes / 1024)} KB)`)
  },
})
