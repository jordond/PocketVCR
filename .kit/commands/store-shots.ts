// `kit store-shots` makes the store screenshots and puts them in the store listing.
//
// For each target it is given a device for, it captures the app's screens with the two Maestro
// suites, `shots` (the `shelf` fixture) and `shots-shelf` (the `full-shelf` fixture), into
// mobile/maestro/screenshots/<target>. Then it renders the store-* pages of shots.pages,
// brand/store/*.html at each set's size, into build/store/<set>, and replaces each set in the
// listing with them, under the names `kit shots export` used:
//
//   iphone-6.9  mobile/fastlane/screenshots/en-US/01_iphone-6.9_1-shelf.png
//   ipad-13     mobile/fastlane/screenshots/en-US/01_ipad-13_1-shelf.png
//   phone       mobile/fastlane/metadata/android/en-US/images/phoneScreenshots/01_1-shelf.png
//
// A set is rendered only when all six of its target's screenshots are there, so a target never
// captured leaves its set in the listing as it is. With no device it captures nothing and renders
// from what is there, which is what a change to the words or the styles needs.
import { defineCommand, ExitCode, KitError } from '@jordond/kit'
import { existsSync } from 'node:fs'
import { copyFile, readdir, rm } from 'node:fs/promises'
import path from 'node:path'

/** Each slide's page in brand/store, and the screenshot of the Maestro flows it shows. */
const SLIDES = [
  { page: '01-shelf', shot: '01-shelf' },
  { page: '02-shelf-full', shot: '07-shelf-full' },
  { page: '03-player', shot: '02-player' },
  { page: '04-search', shot: '03-search' },
  { page: '05-picture', shot: '04-picture' },
  { page: '06-export', shot: '06-export' },
] as const

const APPLE = 'mobile/fastlane/screenshots/en-US'
const GOOGLE = 'mobile/fastlane/metadata/android/en-US/images/phoneScreenshots'

type Target = 'ios' | 'ipad' | 'android'

interface StoreSet {
  target: Target
  set: string
  dir: string
  /** The files of this set in its listing dir, which a new set replaces. */
  ours: (file: string) => boolean
  name: (n: number, slide: string) => string
}

const SETS: StoreSet[] = [
  { target: 'ios', set: 'iphone-6.9', dir: APPLE, ours: (f) => f.includes('_iphone-6.9_'), name: (n, s) => `0${n}_iphone-6.9_${n}-${s}.png` },
  { target: 'ipad', set: 'ipad-13', dir: APPLE, ours: (f) => f.includes('_ipad-13_'), name: (n, s) => `0${n}_ipad-13_${n}-${s}.png` },
  { target: 'android', set: 'phone', dir: GOOGLE, ours: () => true, name: (n, s) => `0${n}_${n}-${s}.png` },
]

/** The slide's name in the listing: its page without the number. */
const slug = (page: string): string => page.replace(/^\d+-/, '')

async function kit(root: string, args: readonly string[]): Promise<void> {
  const self = process.argv[1]
  if (self === undefined) throw new Error('cannot find the running kit')
  const proc = Bun.spawn([process.execPath, '--no-env-file', self, ...args], { cwd: root, stdio: ['ignore', 'inherit', 'inherit'] })
  const code = await proc.exited
  if (code !== 0) throw new KitError(`kit ${args.join(' ')} exited with ${code}`, undefined, ExitCode.failed)
}

const captured = (root: string, target: Target): boolean =>
  SLIDES.every(({ shot }) => existsSync(path.join(root, 'mobile/maestro/screenshots', target, `${shot}.png`)))

export default defineCommand({
  description: 'Capture the screens and render the iPhone, iPad and Play store screenshots into the listing',
  group: 'Develop',
  args: {
    ios: { type: 'string', description: 'Capture the iPhone screens on this simulator (name or UDID)' },
    ipad: { type: 'string', description: 'Capture the iPad screens on this simulator (name or UDID)' },
    android: { type: 'string', description: 'Capture the Android screens on this emulator or device (adb serial)' },
    'skip-build': { type: 'boolean', description: 'Install the last build of each app instead of building it' },
  },
  examples: [
    'kit store-shots --ios <udid> --ipad <udid> --android <serial>',
    'kit store-shots --android emulator-5554   # capture one target again, render every set',
    'kit store-shots                           # render from the screens captured, after a copy change',
    'kit store-shots --dry-run                 # render into build/store, leave the listing',
  ].join('\n'),
  async run(ctx) {
    const root = ctx.root
    if (root === undefined) throw new KitError('No kit.config.ts found', 'Run it inside the repo', ExitCode.config)

    for (const target of ['ios', 'ipad', 'android'] as const) {
      const device = ctx.args[target]
      if (!device) continue
      // One build serves both suites.
      await kit(root, ['shots', target, '--device', device, ...(ctx.args['skip-build'] ? ['--no-build'] : [])])
      await kit(root, ['shots', target, '--device', device, '--suite', 'shots-shelf', '--no-build'])
    }

    const sets = SETS.filter(({ target }) => captured(root, target))
    if (sets.length === 0) {
      throw new KitError('No target has its screenshots captured', 'Pass --ios, --ipad or --android with a device', ExitCode.precondition)
    }
    const skipped = SETS.filter((s) => !sets.includes(s)).map((s) => s.set)
    if (skipped.length > 0) ctx.log.warn(`Not captured, so left as they are in the listing: ${skipped.join(', ')}`)

    await kit(root, ['shots', 'pages', ...sets.flatMap(({ set }) => SLIDES.map(({ page }) => `store-${set}-${page}`))])

    if (ctx.flags.dryRun) {
      ctx.log.success(`Rendered ${sets.map((s) => s.set).join(', ')} into build/store; the listing is unchanged`)
      return
    }
    for (const { set, dir, ours, name } of sets) {
      const listing = path.join(root, dir)
      for (const file of await readdir(listing)) {
        if (file.endsWith('.png') && ours(file)) await rm(path.join(listing, file))
      }
      for (const [i, { page }] of SLIDES.entries()) {
        await copyFile(path.join(root, 'build/store', set, `${page}.png`), path.join(listing, name(i + 1, slug(page))))
      }
    }
    ctx.log.success(`Wrote ${sets.map((s) => s.set).join(', ')} into the store listing`)
  },
})
