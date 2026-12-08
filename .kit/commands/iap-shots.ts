// `kit iap-shots` takes the App Review screenshot of every in-app product and files it where
// `kit iap sync` reads it: brand/iap/<id>.png, named by `apple.reviewScreenshot` in
// contract/products.json. The `shots-iap` suite (flows/iap.yaml) does the taking, as a guest so
// everything is for sale, on the `pvcr-iphone` simulator, which kit boots, and creates as the
// type `devices.ios.simulators` names when it is missing. A product the suite made no screenshot
// for fails the run, and `kit iap check` has the last word.
import { defineCommand, ExitCode, kitArgv, KitError, requireProject, runOrThrow } from '@jordond/kit'
import { copyFile, mkdir, mkdtemp, readdir, rm } from 'node:fs/promises'
import os from 'node:os'
import path from 'node:path'

const PRODUCTS = 'contract/products.json'
const OUT_DIR = 'brand/iap'
const SIMULATOR = 'pvcr-iphone'

const args = {
  device: { type: 'string', description: `Simulator name or UDID (default: ${SIMULATOR}, created if missing)` },
  'no-build': { type: 'boolean', description: 'Install the newest existing build' },
} as const

interface Product {
  id: string
  apple?: { reviewScreenshot?: string }
}

/**
 * Runs kit itself with its output shown, and fails when it does. Its input is closed, so the child
 * never stops to ask.
 */
async function kit(root: string, argv: string[], env: Record<string, string> = {}): Promise<void> {
  const proc = Bun.spawn(kitArgv(...argv), {
    cwd: root,
    env: { ...process.env, ...env },
    stdin: 'ignore',
    stdout: 'inherit',
    stderr: 'inherit',
  })
  const code = await proc.exited
  if (code !== 0) throw new KitError(`kit ${argv.join(' ')} exited with ${code}`, undefined, ExitCode.failed)
}

/**
 * Every PNG under `dir`, by its file name.
 */
async function pngs(dir: string): Promise<Map<string, string>> {
  const found = new Map<string, string>()
  for (const entry of await readdir(dir, { recursive: true, withFileTypes: true })) {
    if (entry.isFile() && entry.name.endsWith('.png')) found.set(entry.name, path.join(entry.parentPath, entry.name))
  }
  return found
}

export default defineCommand({
  description: 'Take the App Review screenshot of every in-app product into brand/iap',
  group: 'Develop',
  args,
  examples:
    'kit iap-shots\nkit iap-shots --no-build   # on the build already there\nkit iap-shots --dry-run    # list the files, take nothing',
  async run(ctx) {
    const root = requireProject(ctx).root
    const productsPath = path.join(root, PRODUCTS)
    const before = await Bun.file(productsPath).text()
    const doc = JSON.parse(before) as { products: Product[] }
    const files = doc.products.map((p) => `${OUT_DIR}/${p.id}.png`)

    if (ctx.flags.dryRun) {
      if (ctx.flags.json) process.stdout.write(`${JSON.stringify({ files, written: false })}\n`)
      else for (const file of files) ctx.log.info(`would write ${file}`)
      return
    }

    // `kit shots --device` takes a UDID only: `kit device boot` resolves a name, boots and waits.
    const boot = kitArgv('device', 'boot', 'ios', '--device', ctx.args.device ?? SIMULATOR, '--yes', '--json')
    const device = (JSON.parse((await runOrThrow(boot, { cwd: root, separate: true })).stdout) as { id: string }).id

    const tmp = await mkdtemp(path.join(os.tmpdir(), 'pocketvcr-iap-shots-'))
    try {
      const shots = ['shots', 'ios', '--suite', 'shots-iap', '--device', device, '--out', tmp]
      if (ctx.args['no-build']) shots.push('--no-build')
      await kit(root, shots, { PVCR_GUEST: '1' })

      const taken = await pngs(tmp)
      const missing = doc.products.filter((p) => !taken.has(`${p.id}.png`)).map((p) => p.id)
      if (missing.length > 0) {
        throw new KitError(
          `No screenshot for: ${missing.join(', ')}`,
          'Add each to mobile/maestro/flows/iap.yaml',
          ExitCode.failed,
        )
      }
      await mkdir(path.join(root, OUT_DIR), { recursive: true })
      for (const product of doc.products) {
        const file = `${OUT_DIR}/${product.id}.png`
        await copyFile(taken.get(`${product.id}.png`) as string, path.join(root, file))
        product.apple = { ...product.apple, reviewScreenshot: file }
      }
    } finally {
      await rm(tmp, { recursive: true, force: true })
    }

    const after = `${JSON.stringify(doc, null, 2)}\n`
    if (after !== before) await Bun.write(productsPath, after)
    await kit(root, ['iap', 'check'])

    if (ctx.flags.json) process.stdout.write(`${JSON.stringify({ files, written: true })}\n`)
    else ctx.log.success(`wrote ${files.length} screenshots to ${OUT_DIR}`)
  },
})
