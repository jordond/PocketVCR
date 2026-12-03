// `kit artwork` regenerates every screenshot, screen recording and rendered image, in order: the
// captures on each device first, then the renders that read them (brand/README.md). It boots the
// device each capture needs, one at a time, and shuts down the ones it booted. The first capture on
// a platform builds the app, and the ones after it install that build.
//
// It stops at the first step that fails. Fix the flow, then carry on with `--from <step>`.
import { defineCommand, ExitCode, kitArgv, KitError, requireProject, runCapture, runOrThrow } from '@jordond/kit'

/**
 * The simulator and emulators the captures run on. The iPhone and the Pixel are the sizes the promo
 * flows tap at: 1206 by 2622 and 1344 by 2992.
 */
const DEVICES = {
  iphone: { target: 'ios', name: 'iPhone 17 Pro' },
  ipad: { target: 'ipad', name: 'pvcr-ipad' },
  pixel: { target: 'android', name: 'kit_pixel_10_pro_xl' },
  fold: { target: 'android', name: 'pvcr_fold' },
} as const
type DeviceKey = keyof typeof DEVICES
type Platform = 'ios' | 'android'

interface Step {
  id: string
  what: string
  /**
   * The device to boot first. Its id is passed as `--device`.
   */
  device?: DeviceKey
  /**
   * The platform whose build the step installs. The first such step builds it.
   */
  platform?: Platform
  argv: string[]
}

const STEPS: Step[] = [
  { id: 'ios-shots', what: 'iPhone stills', device: 'iphone', platform: 'ios', argv: ['shots', 'ios'] },
  {
    id: 'ios-clips',
    what: 'iPhone promo clips a to g and j',
    device: 'iphone',
    platform: 'ios',
    argv: ['promo', 'record', '--platform', 'ios', 'a', 'b', 'c', 'd', 'f', 'g', 'j'],
  },
  { id: 'ipad-shots', what: 'iPad stills', device: 'ipad', platform: 'ios', argv: ['shots', 'ipad'] },
  // `kit iap-shots` boots its own simulator, pvcr-iphone.
  { id: 'iap-shots', what: 'App Review screenshots', platform: 'ios', argv: ['iap-shots'] },
  { id: 'android-shots', what: 'Android stills', device: 'pixel', platform: 'android', argv: ['shots', 'android'] },
  {
    id: 'android-clips',
    what: 'Android promo clips a to j',
    device: 'pixel',
    platform: 'android',
    argv: ['promo', 'record'],
  },
  {
    id: 'fold-shots',
    what: 'Foldable stills',
    device: 'fold',
    platform: 'android',
    argv: ['shots', 'android', '--suite', 'shots-fold,shots-fold-wide,shots-fold-mixtape,shots-fold-outer'],
  },
  { id: 'export', what: 'Store screenshots', argv: ['shots', 'export'] },
  { id: 'promo', what: 'Promo film, three cuts', argv: ['promo'] },
  { id: 'creative', what: 'App Store artwork, README hero, social preview', argv: ['creative'] },
  { id: 'feature', what: 'Play feature graphic', argv: ['feature'] },
  { id: 'og', what: 'Open Graph image', argv: ['og'] },
]
const IDS = STEPS.map((s) => s.id)

const args = {
  from: { type: 'string', description: 'Start at this step and run the rest' },
  only: { type: 'string', description: 'Run these steps only, comma separated' },
  skip: { type: 'string', description: 'Leave these steps out, comma separated' },
  'no-build': { type: 'boolean', description: 'Install the newest existing build on every device' },
} as const

function named(flag: string, value: string | undefined): string[] {
  const ids = (value ?? '')
    .split(',')
    .map((id) => id.trim())
    .filter((id) => id !== '')
  const unknown = ids.filter((id) => !IDS.includes(id))
  if (unknown.length > 0) {
    throw new KitError(
      `--${flag} takes these steps: ${IDS.join(', ')}`,
      `Not a step: ${unknown.join(', ')}`,
      ExitCode.usage,
    )
  }
  return ids
}

function plan(from: string | undefined, only: string | undefined, skip: string | undefined): Step[] {
  const start = named('from', from)[0]
  const kept = named('only', only)
  const left = named('skip', skip)
  return STEPS.slice(start === undefined ? 0 : IDS.indexOf(start))
    .filter((s) => kept.length === 0 || kept.includes(s.id))
    .filter((s) => !left.includes(s.id))
}

/**
 * Runs kit itself with its output shown. Closes its input, so the child never stops to ask.
 */
async function kit(root: string, argv: string[]): Promise<number> {
  const proc = Bun.spawn(kitArgv(...argv), { cwd: root, stdin: 'ignore', stdout: 'inherit', stderr: 'inherit' })
  return proc.exited
}

async function running(): Promise<Set<string>> {
  const out = (await runOrThrow(kitArgv('device', 'list', '--json'), { separate: true })).stdout
  const list = JSON.parse(out.slice(out.indexOf('{'))) as { devices: { id: string; name: string; state: string }[] }
  return new Set(list.devices.filter((d) => d.state === 'booted').flatMap((d) => [d.id, d.name]))
}

/**
 * Boots the device, and returns its UDID or adb serial and whether it was running already.
 */
async function boot(root: string, key: DeviceKey): Promise<{ id: string; ours: boolean }> {
  const { target, name } = DEVICES[key]
  const ours = !(await running()).has(name)
  const out = (
    await runOrThrow(kitArgv('device', 'boot', target, '--device', name, '--yes', '--json'), {
      cwd: root,
      separate: true,
    })
  ).stdout
  const { id } = JSON.parse(out.slice(out.lastIndexOf('{'))) as { id: string }
  return { id, ours }
}

async function shutDown(key: DeviceKey, id: string): Promise<void> {
  if (DEVICES[key].target !== 'android') {
    await runCapture(['xcrun', 'simctl', 'shutdown', id], { separate: true })
    return
  }
  await runCapture(['adb', '-s', id, 'emu', 'kill'], { separate: true })
  // Wait for the emulator to leave adb: the next one would otherwise take its serial while it closes.
  for (let i = 0; i < 60; i++) {
    const devices = (await runCapture(['adb', 'devices'], { separate: true })).stdout
    if (!devices.includes(id)) return
    await new Promise((resolve) => setTimeout(resolve, 500))
  }
}

export default defineCommand({
  description: 'Regenerate every screenshot, promo clip and rendered image: capture on each device, then render',
  group: 'Develop',
  args,
  examples: [
    'kit artwork',
    'kit artwork --from android-shots   # carry on after a failed step',
    'kit artwork --only export,promo    # render again from the captures already there',
    'kit artwork --skip fold-shots',
    'kit artwork --dry-run              # list the steps',
  ].join('\n'),
  async run(ctx) {
    const root = requireProject(ctx).root
    const steps = plan(ctx.args.from, ctx.args.only, ctx.args.skip)

    if (ctx.flags.dryRun) {
      if (ctx.flags.json) process.stdout.write(`${JSON.stringify({ steps: steps.map((s) => s.id) })}\n`)
      else for (const s of steps) ctx.log.step(`${s.id}: kit ${s.argv.join(' ')}`)
      return
    }

    const built = new Set<Platform>()
    const done: string[] = []
    let current: { key: DeviceKey; id: string; ours: boolean } | undefined
    const release = async () => {
      if (current?.ours) await shutDown(current.key, current.id)
      current = undefined
    }

    try {
      for (const step of steps) {
        ctx.log.step(`${step.id}: ${step.what}`)
        if (current !== undefined && current.key !== step.device) await release()
        if (step.device !== undefined && current === undefined) {
          current = { key: step.device, ...(await boot(root, step.device)) }
        }
        const argv = [...step.argv]
        if (current !== undefined) argv.push('--device', current.id)
        if (step.platform !== undefined) {
          if (ctx.args['no-build'] || built.has(step.platform)) argv.push('--no-build')
          built.add(step.platform)
        }
        const code = await kit(root, argv)
        if (code !== 0) {
          throw new KitError(
            `${step.id} failed: kit ${argv.join(' ')} exited with ${code}`,
            `Fix it, then: kit artwork --from ${step.id}`,
            ExitCode.failed,
          )
        }
        done.push(step.id)
      }
    } finally {
      await release()
    }

    if (ctx.flags.json) process.stdout.write(`${JSON.stringify({ steps: done })}\n`)
    else ctx.log.success(`${done.length} steps: ${done.join(', ')}`)
  },
})
