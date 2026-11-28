// `kit iap-shots` takes the App Review screenshot of every in-app product and files it where
// `kit iap sync` reads it: brand/iap/<id>.png, named by `apple.reviewScreenshot` in
// contract/products.json. The `shots-iap` suite (flows/iap.yaml) does the taking, as a guest so
// everything is for sale, on the `pvcr-iphone` simulator, which this command creates when it is
// missing. A product the suite made no screenshot for fails the run, and `kit iap check` has the
// last word.
import { defineCommand, ExitCode, KitError } from '@jordond/kit'
import { copyFile, mkdir, mkdtemp, readdir, rm } from 'node:fs/promises'
import os from 'node:os'
import path from 'node:path'

const PRODUCTS = 'contract/products.json'
const OUT_DIR = 'brand/iap'
const SIMULATOR = 'pvcr-iphone'
const DEVICE_TYPE = 'iPhone-17-Pro-Max'

const args = {
  device: { type: 'string', description: `UDID of the simulator (default: ${SIMULATOR}, created if missing)` },
  'no-build': { type: 'boolean', description: 'Install the newest existing build' },
} as const

interface Product {
  id: string
  apple?: { reviewScreenshot?: string }
}

async function capture(cmd: string[]): Promise<string> {
  const proc = Bun.spawn(cmd, { stdin: 'ignore', stdout: 'pipe', stderr: 'pipe' })
  const [stdout, stderr] = await Promise.all([new Response(proc.stdout).text(), new Response(proc.stderr).text()])
  const code = await proc.exited
  if (code !== 0) throw new Error(`${cmd.join(' ')} exited with ${code}: ${(stderr || stdout).trim()}`)
  return stdout
}

/** Runs kit itself with its output shown, and fails when it does. */
async function kit(root: string, argv: string[], env: Record<string, string> = {}): Promise<void> {
  const self = process.argv[1]
  if (self === undefined) throw new Error('cannot find the running kit')
  const proc = Bun.spawn([process.execPath, '--no-env-file', self, ...argv], {
    cwd: root,
    env: { ...process.env, ...env },
    stdin: 'ignore',
    stdout: 'inherit',
    stderr: 'inherit',
  })
  const code = await proc.exited
  if (code !== 0) throw new KitError(`kit ${argv.join(' ')} exited with ${code}`, undefined, ExitCode.failure)
}

/** The UDID of the simulator named `pvcr-iphone`, made on the newest runtime that has its device type. */
async function simulator(): Promise<string> {
  const devices = JSON.parse(await capture(['xcrun', 'simctl', 'list', 'devices', '-j'])) as {
    devices: Record<string, { name: string; udid: string; isAvailable: boolean }[]>
  }
  const found = Object.values(devices.devices)
    .flat()
    .find((d) => d.name === SIMULATOR && d.isAvailable)
  if (found !== undefined) return found.udid

  const runtimes = JSON.parse(await capture(['xcrun', 'simctl', 'list', 'runtimes', '-j'])) as {
    runtimes: { identifier: string; platform: string; isAvailable: boolean; supportedDeviceTypes?: { identifier: string }[] }[]
  }
  const runtime = runtimes.runtimes
    .filter((r) => r.platform === 'iOS' && r.isAvailable)
    .filter((r) => r.supportedDeviceTypes?.some((d) => d.identifier.endsWith(DEVICE_TYPE)))
    .at(-1)
  if (runtime === undefined) {
    throw new KitError(`No iOS runtime has the ${DEVICE_TYPE}`, 'Install one in Xcode, or pass --device', ExitCode.precondition)
  }
  const type = `com.apple.CoreSimulator.SimDeviceType.${DEVICE_TYPE}`
  return (await capture(['xcrun', 'simctl', 'create', SIMULATOR, type, runtime.identifier])).trim()
}

/** Every PNG under `dir`, by its file name. */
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
  examples: 'kit iap-shots\nkit iap-shots --no-build   # on the build already there\nkit iap-shots --dry-run    # list the files, take nothing',
  async run(ctx) {
    if (ctx.root === undefined) throw new KitError('No kit.config.ts found', 'Run `kit iap-shots` inside the repo', ExitCode.config)
    const root = ctx.root
    const productsPath = path.join(root, PRODUCTS)
    const before = await Bun.file(productsPath).text()
    const doc = JSON.parse(before) as { products: Product[] }
    const files = doc.products.map((p) => `${OUT_DIR}/${p.id}.png`)

    if (ctx.flags.dryRun) {
      if (ctx.flags.json) process.stdout.write(`${JSON.stringify({ files, written: false })}\n`)
      else for (const file of files) ctx.log.info(`would write ${file}`)
      return
    }

    const device = ctx.args.device ?? (await simulator())
    await capture(['xcrun', 'simctl', 'bootstatus', device, '-b'])

    const tmp = await mkdtemp(path.join(os.tmpdir(), 'pocketvcr-iap-shots-'))
    try {
      const shots = ['shots', 'ios', '--suite', 'shots-iap', '--device', device, '--out', tmp]
      if (ctx.args['no-build']) shots.push('--no-build')
      await kit(root, shots, { PVCR_GUEST: '1' })

      const taken = await pngs(tmp)
      const missing = doc.products.filter((p) => !taken.has(`${p.id}.png`)).map((p) => p.id)
      if (missing.length > 0) {
        throw new KitError(`No screenshot for: ${missing.join(', ')}`, 'Add each to mobile/maestro/flows/iap.yaml', ExitCode.failure)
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
