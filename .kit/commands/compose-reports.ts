// `kit compose-reports` writes the Compose compiler's stability reports and metrics for a module
// (default core) on one platform (default jvm), into build/compose-reports/out/<module>.
//
// The toolchain has no setting for them, so the command adds the Compose plugin's reportsDestination
// and metricsDestination to the module's module.yaml for the build, under settings@<platform>, and
// puts the file back however the build ends. It builds into build/compose-reports, so the normal
// build's cache is untouched. The first run is a cold build, later ones are incremental.
import { defineCommand, ExitCode, KitError, onCleanup, run } from '@jordond/kit'
import { readFile, writeFile } from 'node:fs/promises'
import path from 'node:path'
import { requireRoot } from './_lib/root'

const PLUGIN = 'plugin:androidx.compose.compiler.plugins.kotlin'
const BUILD_DIR = 'build/compose-reports'

/**
 * The module's directory, from project.yaml's module list, by its last path segment.
 */
async function moduleDir(root: string, name: string): Promise<string> {
  const project = await readFile(path.join(root, 'project.yaml'), 'utf8')
  const dirs = [...project.matchAll(/^\s*-\s*(\S+)\s*$/gm)].map((m) => m[1] ?? '')
  const dir = dirs.find((d) => path.basename(d) === name)
  if (dir === undefined) {
    throw new KitError(
      `No module named ${name} in project.yaml`,
      `Modules: ${dirs.map((d) => path.basename(d)).join(', ')}`,
      ExitCode.usage,
    )
  }
  return path.join(root, dir)
}

/**
 * What the module's own reports (not its tests') say: the composables that restart but cannot skip,
 * and each unstable parameter of a composable, as `Function.param: Type`. With strong skipping an
 * unstable parameter is compared by identity, so it costs only when a new instance is passed.
 */
async function summarise(out: string, name: string): Promise<{ unskippable: string[]; unstableParams: string[] }> {
  const text = await readFile(path.join(out, `${name}-composables.txt`), 'utf8').catch(() => '')
  const unskippable: string[] = []
  const unstableParams: string[] = []
  let fn = ''
  for (const line of text.split('\n')) {
    const head = line.match(/^((?:\S.*? )?)fun (?:[\w.<>]+\.)?(\w+)\(/)
    if (head !== null) {
      fn = head[2] ?? ''
      const modifiers = head[1] ?? ''
      if (modifiers.startsWith('restartable') && !modifiers.includes('skippable')) unskippable.push(fn)
      continue
    }
    const param = line.match(/^ {2}unstable (\S+): (.+)$/)
    if (param !== null) unstableParams.push(`${fn}.${param[1]}: ${param[2]}`)
  }
  return { unskippable, unstableParams }
}

export default defineCommand({
  description: "Write the Compose compiler's stability reports and metrics for a module",
  group: 'Quality',
  args: {
    module: { type: 'string', short: 'm', description: 'The module to report on (default core)' },
    platform: { type: 'string', short: 'p', description: 'The platform to compile for (default jvm)' },
  },
  examples: 'kit compose-reports\nkit compose-reports -m core -p android',
  async run(ctx) {
    const root = requireRoot(ctx, 'kit compose-reports')
    const name = (ctx.args.module as string | undefined) ?? 'core'
    const platform = (ctx.args.platform as string | undefined) ?? 'jvm'
    const dir = await moduleDir(root, name)
    const yamlPath = path.join(dir, 'module.yaml')
    const original = await readFile(yamlPath, 'utf8')
    const section = `settings@${platform}:`
    if (original.split('\n').some((line) => line.trimEnd() === section)) {
      throw new KitError(
        `${path.relative(root, yamlPath)} already has ${section}`,
        'Add the reportsDestination and metricsDestination options there by hand',
        ExitCode.precondition,
      )
    }

    const out = path.join(root, BUILD_DIR, 'out', name)
    const args = [`${PLUGIN}:reportsDestination=${out}`, `${PLUGIN}:metricsDestination=${out}`]
    const patched = `${original.trimEnd()}\n\n${section}\n  kotlin:\n    freeCompilerArgs:\n${args.map((a) => `      - -P\n      - ${a}\n`).join('')}`
    const cmd = [
      path.join(root, 'kotlin'),
      'build',
      '--build-dir',
      path.join(root, BUILD_DIR),
      '-m',
      name,
      '-p',
      platform,
    ]
    if (ctx.flags.dryRun) {
      ctx.log.info(`would add to ${path.relative(root, yamlPath)}:\n${patched.slice(original.trimEnd().length)}`)
      ctx.log.info(`would run: ${cmd.join(' ')}`)
      return
    }

    // The out directory is kept: a build with nothing to compile writes no reports, and the last
    // ones still hold. The compiler writes each file whole when it does compile.
    let restored = false
    const restore = async () => {
      if (restored) return
      restored = true
      await writeFile(yamlPath, original)
    }
    const unregister = onCleanup(restore)
    let code: number
    try {
      await writeFile(yamlPath, patched)
      code = await run(cmd, { cwd: root })
    } finally {
      await restore()
      unregister()
    }
    if (code !== 0) throw new KitError(`The build exited with ${code}`, undefined, ExitCode.failed)

    const { unskippable, unstableParams } = await summarise(out, name)
    if (ctx.flags.json) {
      process.stdout.write(`${JSON.stringify({ out: path.relative(root, out), unskippable, unstableParams })}\n`)
      return
    }
    ctx.log.success(`reports in ${path.relative(root, out)}`)
    ctx.log.info(
      `${unskippable.length} composables that restart but do not skip, ${unstableParams.length} unstable parameters`,
    )
    for (const fn of unskippable) ctx.log.dim(`  not skippable: ${fn}`)
    for (const p of unstableParams) ctx.log.dim(`  unstable: ${p}`)
  },
})
