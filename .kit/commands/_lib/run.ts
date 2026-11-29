// The process helpers the repo commands share. kit's own `run*` exports cover a child whose output
// is shown or merged. These keep stdout and stderr apart, so a command can parse one and report the
// other when the child fails.
import { ExitCode, KitError } from '@jordond/kit'

export type Captured = { code: number; stdout: string; stderr: string }

/**
 * Runs `cmd` with no input and both outputs captured, whatever it exits with.
 */
export async function capture(cmd: readonly string[], cwd?: string): Promise<Captured> {
  const proc = Bun.spawn([...cmd], { cwd, stdin: 'ignore', stdout: 'pipe', stderr: 'pipe' })
  const [stdout, stderr] = await Promise.all([new Response(proc.stdout).text(), new Response(proc.stderr).text()])
  return { code: await proc.exited, stdout, stderr }
}

/**
 * Runs `cmd` as {@link capture} does and gives its stdout, or throws a {@link KitError} with the
 * command line and what it wrote when it exits non-zero.
 */
export async function must(cmd: readonly string[], cwd?: string): Promise<string> {
  const { code, stdout, stderr } = await capture(cmd, cwd)
  if (code !== 0) {
    throw new KitError(`${cmd.join(' ')} exited with ${code}: ${(stderr || stdout).trim()}`, undefined, ExitCode.failed)
  }
  return stdout
}

/**
 * The command line that runs the kit this command runs in, with `argv` after it. A repo command
 * starts kit again as a child to use a built-in whose own flags (`--quiet`, `--out`) must differ
 * from the caller's, which `ctx.builtin` cannot set.
 */
export function kitCommand(...argv: string[]): string[] {
  const self = process.argv[1]
  if (self === undefined) throw new KitError('cannot find the running kit', undefined, ExitCode.failed)
  return [process.execPath, '--no-env-file', self, ...argv]
}

export type Tool = { name: string; brew: string; apt: string }

/**
 * Throws a {@link KitError} listing every one of `tools` that is not on PATH, with how to install them.
 */
export function requireTools(command: string, tools: readonly Tool[]): void {
  const missing = tools.filter((tool) => Bun.which(tool.name) === null)
  if (missing.length === 0) return
  const brew = [...new Set(missing.map((tool) => tool.brew))].join(' ')
  const apt = [...new Set(missing.map((tool) => tool.apt))].join(' ')
  throw new KitError(
    `${command} needs ${missing.map((tool) => tool.name).join(', ')} on PATH`,
    `brew install ${brew}, or apt install ${apt}`,
    ExitCode.precondition,
  )
}

export const MAGICK: Tool = { name: 'magick', brew: 'imagemagick', apt: 'imagemagick' }
export const FFMPEG: Tool = { name: 'ffmpeg', brew: 'ffmpeg', apt: 'ffmpeg' }
