// What `kit og`, `kit feature` and `kit creative` share: `kit shots pages` renders a page of
// shots.pages (kit.config.ts) at twice its size, serving the repo over local http because headless
// Chrome drops @font-face fetches on file://, and writes an RGB PNG with no alpha at exactly the
// declared size. Where a page needs more than the render (fewer colours, a smaller copy), magick
// turns it into the file the repo keeps.
import { ExitCode, KitError, kitArgv, requireTools, runOrThrow, type Tool } from '@jordond/kit'
import { copyFile, mkdtemp, rm } from 'node:fs/promises'
import os from 'node:os'
import path from 'node:path'

export const MAGICK: Tool = { name: 'magick', brew: 'imagemagick', apt: 'imagemagick' }

/**
 * Without these every run stamps a new date into the PNG, and a run that changes nothing dirties git.
 */
export const PNG_STABLE = ['-strip', '-define', 'png:exclude-chunks=date,time'] as const

export type Page = {
  /**
   * The page's name in shots.pages.
   */
  page: string
  /**
   * The file `kit shots pages` writes for it.
   */
  rendered: string
  /**
   * Where the result goes, from the repo root.
   */
  out: string
  /**
   * The magick options between the render and the result, which is written as `format`. Without
   * them the render is the result, copied as `kit shots pages` wrote it.
   */
  convert?: readonly string[]
  format?: 'PNG8' | 'PNG24'
  /**
   * The size magick's result must come out at, as `WxH`. A page copied as it is needs none:
   * `kit shots pages` fails when a render is not its declared size.
   */
  exact?: string
}

export type Rendered = { file: string; bytes: number }

/**
 * Renders each of `pages` and copies the result under `root`. With `dryRun` it renders them and
 * copies nothing. `command` names the caller in errors and in its temporary directory.
 */
export async function renderPages(
  root: string,
  command: string,
  pages: readonly Page[],
  dryRun: boolean,
): Promise<Rendered[]> {
  requireTools(`kit ${command}`, [MAGICK])
  const tmp = await mkdtemp(path.join(os.tmpdir(), `pocketvcr-${command}-`))
  try {
    const written: Rendered[] = []
    for (const { page, rendered, out, convert, format, exact } of pages) {
      await runOrThrow(kitArgv('shots', 'pages', page, '--out', tmp, '--quiet'), { cwd: root, separate: true })
      const staged = path.join(tmp, path.basename(out))
      if (convert === undefined) {
        if (rendered !== path.basename(out)) await copyFile(path.join(tmp, rendered), staged)
      } else {
        await runOrThrow(
          ['magick', path.join(tmp, rendered), ...convert, ...PNG_STABLE, `${format ?? 'PNG24'}:${staged}`],
          { cwd: root, separate: true },
        )
      }
      if (exact !== undefined) {
        const { stdout } = await runOrThrow(['magick', 'identify', '-format', '%wx%h', staged], {
          cwd: root,
          separate: true,
        })
        const made = stdout.trim()
        if (made !== exact) {
          throw new KitError(
            `${path.basename(out)} came out ${made}, and it must be exactly ${exact}`,
            undefined,
            ExitCode.failed,
          )
        }
      }
      if (!dryRun) await copyFile(staged, path.join(root, out))
      written.push({ file: out, bytes: Bun.file(staged).size })
    }
    return written
  } finally {
    await rm(tmp, { recursive: true, force: true })
  }
}
