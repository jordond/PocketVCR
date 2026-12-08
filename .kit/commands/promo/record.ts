// `kit promo record` records the screen footage for the promo film: one MP4 for each clip, from the
// Android emulator into mobile/maestro/recordings/android, or with `--platform ios` from the iPhone
// simulator into mobile/maestro/recordings/ios, for the App Store's app preview. Each clip is a
// Maestro suite run by `kit qa`, so it gets the same build, 9:41 status bar and `shelf` fixture as
// the store screenshots (`promo-*` in kit.config.ts, flows/promo-*.yaml). The flow does the
// interaction, and tells this command when to start and stop recording, and where to tap, through
// subflows/record.js, which calls a server this command runs on 127.0.0.1:47613 for as long as it runs.
//
// The recorder is kit's (`startScreenRecording`), which takes the display at its native size.
//
// Android: the emulator's own recorder (`adb emu screenrecord`), 1344 by 2992 at up to 60 frames a
// second, in VP9: the file is named `.webm`. Taps go through `adb shell input`.
//
// iOS: `simctl io recordVideo`, 1206 by 2622 on the iPhone 17 Pro, in H.264, a frame each time the
// screen changes, up to 60 a second.
// Taps and held presses go to the XCTest runner Maestro has on the simulator while a flow runs
// (its `/touch`, in points), the same runner Maestro taps through, without Maestro's wait for a
// still screen before and after.
//
// Either recording is re-encoded to H.264 with the frame times it had, so a frame the device did not
// draw is not made up.
import {
  defineCommand,
  emitJson,
  ExitCode,
  type KitContext,
  KitError,
  requireProject,
  requireTools,
  runCapture,
  runOrThrow,
  type ScreenRecording,
  startScreenRecording,
} from '@jordond/kit'
import { mkdir, mkdtemp, rm } from 'node:fs/promises'
import os from 'node:os'
import path from 'node:path'

const PORT = 47613
/**
 * Stillness kept on each side of the action, so the film has room to trim.
 */
const STILL_MS = 600
const CLIPS = [
  'a-taping',
  'b-insert',
  'c-search',
  'd-picture',
  'f-export',
  'g-shelf-views',
  'h-fullscreen',
  'i-vhs',
  'j-mixtape',
] as const
type Clip = (typeof CLIPS)[number]
const PLATFORMS = ['android', 'ios'] as const
type Platform = (typeof PLATFORMS)[number]

const args = {
  platform: { type: 'string', description: 'android (the default) or ios' },
  device: {
    type: 'string',
    description: 'adb serial of the emulator, or UDID of the simulator (default: the one running)',
  },
  'no-build': { type: 'boolean', description: 'Install the newest existing build' },
} as const

const sleep = (ms: number) => new Promise((resolve) => setTimeout(resolve, ms))

/**
 * `a` or `a-taping` names a-taping.
 */
function parseClips(asked: string[]): Clip[] {
  if (asked.length === 0) return [...CLIPS]
  return asked.map((name) => {
    const clip = CLIPS.find((c) => c === name || c.split('-')[0] === name)
    if (clip === undefined)
      throw new KitError(
        `kit promo record takes these clips: ${CLIPS.join(', ')}`,
        'kit promo record --help',
        ExitCode.usage,
      )
    return clip
  })
}

function parsePlatform(flag: string | undefined): Platform {
  if (flag === undefined || flag === '') return 'android'
  const platform = PLATFORMS.find((p) => p === flag)
  if (platform === undefined)
    throw new KitError(`--platform is android or ios, not ${flag}`, 'kit promo record --help', ExitCode.usage)
  return platform
}

const outDir = (platform: Platform) => `mobile/maestro/recordings/${platform}`

async function emulator(flag: string | undefined): Promise<string> {
  if (flag !== undefined && flag !== '') return flag
  const running = (await runOrThrow(['adb', 'devices'], { separate: true })).stdout
    .split('\n')
    .map((line) => line.split('\t'))
    .filter(([serial, state]) => serial?.startsWith('emulator-') && state === 'device')
    .map(([serial]) => serial as string)
  if (running.length !== 1) {
    throw new KitError(
      running.length === 0
        ? 'kit promo record needs a running Android emulator'
        : `${running.length} emulators are running`,
      'Boot the 1344 by 2992 one the store screenshots use: kit device boot android --device kit_pixel_10_pro_xl, or pass --device',
      ExitCode.precondition,
    )
  }
  return running[0] as string
}

async function simulator(flag: string | undefined): Promise<string> {
  if (flag !== undefined && flag !== '') return flag
  const json = JSON.parse(
    (await runOrThrow(['xcrun', 'simctl', 'list', 'devices', 'booted', '--json'], { separate: true })).stdout,
  ) as {
    devices: Record<string, { udid: string; name: string }[]>
  }
  const booted = Object.values(json.devices).flat()
  if (booted.length !== 1) {
    throw new KitError(
      booted.length === 0
        ? 'kit promo record --platform ios needs a booted simulator'
        : `${booted.length} simulators are booted`,
      'Boot the 1206 by 2622 iPhone the store screenshots use (an iPhone 17 Pro), or pass --device <UDID>',
      ExitCode.precondition,
    )
  }
  return (booted[0] as { udid: string }).udid
}

async function measure(file: string): Promise<{ seconds: number; width: number; height: number; fps: number }> {
  const out = (
    await runOrThrow(
      [
        'ffprobe',
        '-v',
        'error',
        '-select_streams',
        'v',
        '-count_frames',
        '-show_entries',
        'stream=width,height,nb_read_frames:format=duration',
        '-of',
        'json',
        file,
      ],
      { separate: true },
    )
  ).stdout
  const json = JSON.parse(out) as {
    streams: { width: number; height: number; nb_read_frames: string }[]
    format: { duration: string }
  }
  const stream = json.streams[0]
  const seconds = Number(json.format.duration)
  return {
    seconds,
    width: stream?.width ?? 0,
    height: stream?.height ?? 0,
    fps: Number(stream?.nb_read_frames ?? 0) / seconds,
  }
}

/**
 * What each platform does beside the recording: say how its display is turned, and touch it at a
 * point in percent of the screen.
 */
interface Device {
  readonly ext: string
  /**
   * Whether a recording can end before it was stopped: a recorder that writes a frame only on a
   * change. Its length is then timed here, from the first frame to the stop.
   */
  readonly timed: boolean
  /**
   * The quarter turns the display is at.
   */
  turns(): Promise<number>
  /**
   * A tap, or with `ms` above 0 a press held that long.
   */
  touch(x: number, y: number, ms: number): Promise<void>
}

class AndroidDevice implements Device {
  readonly ext = 'webm'
  readonly timed = false
  private size: { width: number; height: number } | undefined

  constructor(private readonly serial: string) {}

  async prepare(): Promise<void> {
    // Fullscreen hides the system bars, and the first time it does Android explains how to bring
    // them back in a dialog over the picture. Marked as seen, it never comes.
    await runOrThrow(
      ['adb', '-s', this.serial, 'shell', 'settings', 'put', 'secure', 'immersive_mode_confirmations', 'confirmed'],
      { separate: true },
    )
    // The emulator's screen reports itself as a stylus too, so the first tap in a text field brings up
    // the keyboard's "Try out your stylus" over the label maker. With handwriting off it never does.
    await runOrThrow(
      ['adb', '-s', this.serial, 'shell', 'settings', 'put', 'secure', 'stylus_handwriting_enabled', '0'],
      { separate: true },
    )
  }

  /**
   * The emulator records its display as it is built, upright, whichever way the app has turned it.
   */
  async turns(): Promise<number> {
    const window = (
      await runOrThrow(['adb', '-s', this.serial, 'shell', 'dumpsys', 'window', 'displays'], { separate: true })
    ).stdout
    return Number(/mCurrentRotation=ROTATION_(\d+)/.exec(window)?.[1] ?? 0) / 90
  }

  /**
   * Sent with `adb shell input`. On a moving screen a Maestro tap waits seconds for a still one,
   * before and after, and a Maestro swipe as long again, so the pace of a clip would be Maestro's.
   */
  async touch(x: number, y: number, ms: number): Promise<void> {
    if (this.size === undefined) {
      const out = (await runOrThrow(['adb', '-s', this.serial, 'shell', 'wm', 'size'], { separate: true })).stdout
      const found = /(\d+)x(\d+)\s*$/.exec(out.trim())
      if (found === null) throw new Error(`no display size in: ${out.trim()}`)
      this.size = { width: Number(found[1]), height: Number(found[2]) }
    }
    const px = String(Math.round((this.size.width * x) / 100))
    const py = String(Math.round((this.size.height * y) / 100))
    const input = ms > 0 ? ['swipe', px, py, px, py, String(ms)] : ['tap', px, py]
    await runOrThrow(['adb', '-s', this.serial, 'shell', 'input', ...input], { separate: true })
  }
}

class IosDevice implements Device {
  readonly ext = 'mov'
  readonly timed = true
  /**
   * The runner's port and the screen in points, found again for each flow: each run starts a runner.
   */
  private runner: { port: number; width: number; height: number } | undefined

  constructor(private readonly udid: string) {}

  async prepare(): Promise<void> {
    // The label maker's typing: no suggestion bar over the keyboard and no word changed as it is
    // typed, and the swipe-to-type introduction marked as seen, so it never covers the keys.
    // Older iOS reads these from com.apple.Preferences, newer from com.apple.keyboard.preferences.
    for (const domain of ['com.apple.Preferences', 'com.apple.keyboard.preferences']) {
      const prefs = ['xcrun', 'simctl', 'spawn', this.udid, 'defaults', 'write', domain]
      await runOrThrow([...prefs, 'KeyboardPrediction', '-bool', 'NO'], { separate: true })
      await runOrThrow([...prefs, 'KeyboardAutocorrection', '-bool', 'NO'], { separate: true })
      await runOrThrow([...prefs, 'KeyboardShowPredictionBar', '-bool', 'NO'], { separate: true })
      await runOrThrow([...prefs, 'DidShowContinuousPathIntroduction', '-bool', 'YES'], { separate: true })
    }
  }

  async turns(): Promise<number> {
    // Each flow starts a runner, and a recording starts once in each flow.
    this.runner = undefined
    return 0
  }

  private async findRunner(): Promise<{ port: number; width: number; height: number }> {
    if (this.runner !== undefined) return this.runner
    const pids = (
      await runCapture(['pgrep', '-f', `Devices/${this.udid}/.*maestro-driver-iosUITests-Runner`], { separate: true })
    ).stdout
      .trim()
      .split('\n')
      .filter(Boolean)
    for (const pid of pids) {
      const out = (await runCapture(['lsof', '-nP', '-a', '-p', pid, '-iTCP', '-sTCP:LISTEN'], { separate: true }))
        .stdout
      const port = Number(/127\.0\.0\.1:(\d+) \(LISTEN\)/.exec(out)?.[1] ?? 0)
      if (port === 0) continue
      const response = await fetch(`http://127.0.0.1:${port}/deviceInfo`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: '{}',
      })
      if (!response.ok) continue
      const info = (await response.json()) as { widthPoints: number; heightPoints: number }
      this.runner = { port, width: info.widthPoints, height: info.heightPoints }
      return this.runner
    }
    throw new Error(`no Maestro runner is listening on simulator ${this.udid}`)
  }

  async touch(x: number, y: number, ms: number): Promise<void> {
    const runner = await this.findRunner()
    const response = await fetch(`http://127.0.0.1:${runner.port}/touch`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        x: (runner.width * x) / 100,
        y: (runner.height * y) / 100,
        duration: ms > 0 ? ms / 1000 : null,
      }),
    })
    if (!response.ok) throw new Error(`the Maestro runner answered ${response.status}: ${await response.text()}`)
  }
}

type Recording = { file: string; turns: number; seconds?: number }

/**
 * One recording at a time, started and stopped by the flow through record.js.
 */
class Recorder {
  private current: { clip: string; recording: ScreenRecording; turns: number; since: number } | undefined
  /**
   * Each clip's recording, the quarter turns the display was at when it started, and how long it ran.
   */
  readonly done = new Map<string, Recording>()

  constructor(
    private readonly ctx: KitContext,
    private readonly platform: Platform,
    private readonly deviceId: string,
    private readonly device: Device,
    private readonly tmp: string,
  ) {}

  async start(clip: string): Promise<void> {
    if (this.current !== undefined) await this.abort()
    const turns = await this.device.turns()
    // Returns once frames are being written: on iOS at the first frame, the movie's 0.
    const recording = await startScreenRecording(
      this.ctx,
      this.platform,
      this.deviceId,
      path.join(this.tmp, `${clip}.${this.device.ext}`),
    )
    this.current = { clip, recording, turns, since: performance.now() }
    await sleep(STILL_MS)
  }

  async stop(clip: string): Promise<void> {
    const current = this.current
    if (current?.clip !== clip) throw new Error(`${clip} is not recording`)
    await sleep(STILL_MS)
    const seconds = this.device.timed ? (performance.now() - current.since) / 1000 : undefined
    this.current = undefined
    // Returns once the file is complete.
    await current.recording.stop()
    this.done.set(clip, { file: current.recording.file, turns: current.turns, seconds })
  }

  /**
   * A tap, or a press held for `ms`, at `x`% and `y`% of the screen.
   */
  async touch(x: number, y: number, ms: number): Promise<void> {
    if (!(x >= 0 && x <= 100 && y >= 0 && y <= 100)) throw new Error(`no point at ${x}%, ${y}%`)
    await this.device.touch(x, y, ms)
  }

  /**
   * Stops a recording the flow left running, when it failed, and throws it away.
   */
  async abort(): Promise<void> {
    const current = this.current
    this.current = undefined
    await current?.recording.cancel()
  }
}

function serve(recorder: Recorder, platform: Platform, log: KitContext['log'], verbose: boolean): { stop: () => void } {
  const server = Bun.serve({
    hostname: '127.0.0.1',
    port: PORT,
    idleTimeout: 60,
    async fetch(request: Request) {
      const url = new URL(request.url)
      const clip = url.searchParams.get('clip') ?? ''
      if (verbose) log.dim(`${(performance.now() / 1000).toFixed(2)} ${url.pathname}`)
      try {
        if (url.pathname === '/start') {
          await recorder.start(clip)
          log.step(`recording ${clip}`)
        } else if (url.pathname === '/stop') {
          await recorder.stop(clip)
          log.step(`stopped ${clip}`)
        } else if (url.pathname === '/pause') {
          await sleep(Math.min(Number(url.searchParams.get('ms') ?? 0), 20_000))
        } else if (url.pathname === '/tap' || url.pathname === '/hold') {
          // A flow gives a point for each platform where their layouts differ: IOS_X and IOS_Y.
          const at = (name: string) => {
            const own = platform === 'ios' ? url.searchParams.get(`ios_${name}`) : null
            return Number(own !== null && own !== '' ? own : url.searchParams.get(name))
          }
          await recorder.touch(
            at('x'),
            at('y'),
            url.pathname === '/hold' ? Math.min(Number(url.searchParams.get('ms')), 20_000) : 0,
          )
        } else {
          return new Response('Not found', { status: 404 })
        }
        return new Response('ok')
      } catch (error) {
        return new Response(String(error), { status: 500 })
      }
    },
  })
  return { stop: () => void server.stop(true) }
}

/**
 * H.264 at a quality no one sees through, keeping the recorder's frame times, turned the way the
 * display was: a quarter turn back for each quarter turn of the display.
 *
 * simctl writes a frame only when the screen changes, at 1/600 s, so its times are kept at the
 * source's time base (left to itself the encoder rounds them to 1/15 s, and frames drawn apart land
 * on one time). A screen that is still at the end has no frame after it went still, so the movie
 * would stop there: its last frame is shown again once, at the moment recording stopped, so the
 * stillness lasts as long as it did on the device.
 */
async function encode(recording: Recording, mp4: string): Promise<void> {
  const filters = [['', 'transpose=cclock', 'hflip,vflip', 'transpose=clock'][recording.turns % 4] ?? '']
  // No B-frames either: with them, the jump to that last frame leaves the movie's length short of it.
  const timing = recording.seconds === undefined ? [] : ['-enc_time_base', 'demux', '-bf', '0']
  if (recording.seconds !== undefined) {
    const frames = (
      await runOrThrow(
        [
          'ffprobe',
          '-v',
          'error',
          '-select_streams',
          'v',
          '-show_entries',
          'frame=pts_time',
          '-of',
          'csv=p=0',
          recording.file,
        ],
        { separate: true },
      )
    ).stdout
      .trim()
      .split('\n')
      .map(Number)
    const last = frames.at(-1) ?? 0
    if (recording.seconds > last + 0.05) {
      filters.push(
        `tpad=stop=1:stop_mode=clone`,
        `setpts=if(eq(N\\,${frames.length})\\,${recording.seconds.toFixed(3)}/TB\\,PTS)`,
      )
    }
  }
  const vf = filters.filter((f) => f !== '').join(',')
  await runOrThrow(
    [
      'ffmpeg',
      '-y',
      '-loglevel',
      'error',
      '-i',
      recording.file,
      ...(vf === '' ? [] : ['-vf', vf]),
      '-fps_mode',
      'passthrough',
      '-c:v',
      'libx264',
      ...timing,
      '-preset',
      'slow',
      '-crf',
      '14',
      '-pix_fmt',
      'yuv420p',
      '-movflags',
      '+faststart',
      '-an',
      mp4,
    ],
    { separate: true },
  )
}

export default defineCommand({
  description:
    'Record the promo film screen footage on the Android emulator or the iPhone simulator, into mobile/maestro/recordings/<platform>',
  group: 'Develop',
  args,
  examples: [
    'kit promo record                  # every clip, a-taping to j-mixtape, on Android',
    'kit promo record a c              # some clips, by letter or by name',
    'kit promo record b --no-build',
    'kit promo record --platform ios a b c d f g j   # the App Store cut',
  ].join('\n'),
  async run(ctx: KitContext<typeof args>) {
    const root = requireProject(ctx).root
    const clips = parseClips(ctx.positionals)
    const platform = parsePlatform(ctx.args.platform)
    const out = outDir(platform)
    requireTools('kit promo record', [{ name: 'ffmpeg' }, { name: 'ffprobe', brew: 'ffmpeg', apt: 'ffmpeg' }])
    if (ctx.flags.dryRun) {
      if (ctx.flags.json)
        emitJson({ platform, files: clips.map((clip) => ({ clip, file: `${out}/${clip}.mp4` })), written: false })
      else
        for (const clip of clips)
          ctx.log.step(`kit qa ${platform} --suite promo-${clip}, recording to ${out}/${clip}.mp4`)
      return
    }
    let deviceId: string
    let device: Device
    if (platform === 'ios') {
      deviceId = await simulator(ctx.args.device)
      const ios = new IosDevice(deviceId)
      await ios.prepare()
      device = ios
    } else {
      deviceId = await emulator(ctx.args.device)
      const android = new AndroidDevice(deviceId)
      await android.prepare()
      device = android
    }

    const tmp = await mkdtemp(path.join(os.tmpdir(), 'pocketvcr-record-'))
    const recorder = new Recorder(ctx, platform, deviceId, device, tmp)
    const server = serve(recorder, platform, ctx.log, ctx.flags.verbose)
    const failed: Clip[] = []
    const written: { clip: Clip; file: string; seconds: number; width: number; height: number; fps: number }[] = []
    try {
      await mkdir(path.join(root, out), { recursive: true })
      for (const [i, clip] of clips.entries()) {
        ctx.log.step(`clip ${clip}`)
        process.exitCode = undefined
        await ctx.builtin('qa', {
          positionals: [platform],
          args: { suite: `promo-${clip}`, device: deviceId, 'no-build': ctx.args['no-build'] === true || i > 0 },
        })
        await recorder.abort()
        const recorded = recorder.done.get(clip)
        if (process.exitCode !== undefined && process.exitCode !== 0) {
          failed.push(clip)
          continue
        }
        if (recorded === undefined) {
          ctx.log.error(
            `promo-${clip} passed but recorded nothing`,
            'The flow must run subflows/record.js with MARK start and stop',
          )
          failed.push(clip)
          continue
        }
        const file = `${out}/${clip}.mp4`
        await encode(recorded, path.join(root, file))
        written.push({ clip, file, ...(await measure(path.join(root, file))) })
      }
    } finally {
      await recorder.abort()
      server.stop()
      await rm(tmp, { recursive: true, force: true })
    }

    process.exitCode = failed.length > 0 ? ExitCode.failed : undefined
    if (ctx.flags.json) {
      emitJson({ platform, device: deviceId, files: written, failed })
      return
    }
    for (const w of written) {
      ctx.log.success(`${w.file}: ${w.seconds.toFixed(1)} s, ${w.width}x${w.height}, ${w.fps.toFixed(1)} fps`)
    }
    if (failed.length > 0)
      ctx.log.error(
        `Not recorded: ${failed.join(', ')}`,
        `Maestro output: mobile/maestro/output/${platform}-promo-<clip>`,
      )
  },
})
