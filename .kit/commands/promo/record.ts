// `kit promo record` records the screen footage for the promo film: one MP4 for each clip, from the
// Android emulator, into mobile/maestro/recordings/android. Each clip is a Maestro suite run by
// `kit qa`, so it gets the same build, 9:41 status bar and `shelf` fixture as the store screenshots
// (`promo-*` in kit.config.ts, flows/promo-*.yaml). The flow does the interaction, and tells this
// command when to start and stop recording through subflows/record.js, which calls a server this
// command runs on 127.0.0.1:47613 for as long as it runs.
//
// The recorder is the emulator's own (`adb emu screenrecord`), which takes the display at its
// native size, 1344 by 2992, at up to 60 frames a second, in VP9. The device's `screenrecord` cannot:
// its encoder refuses that size and falls back to 720 by 1280, and Maestro's own recording is
// `screenrecord` at 100 kbit/s. The WebM is re-encoded to H.264 with the frame times it had, so a
// frame the emulator did not draw is not made up.
import { defineCommand, ExitCode, KitError, type KitContext } from '@jordond/kit'
import { mkdir, mkdtemp, rm, stat } from 'node:fs/promises'
import os from 'node:os'
import path from 'node:path'

const OUT_DIR = 'mobile/maestro/recordings/android'
const PORT = 47613
/** Stillness kept on each side of the action, so the film has room to trim. */
const STILL_MS = 600
const CLIPS = ['a-taping', 'b-insert', 'c-search', 'd-picture', 'e-label', 'f-export', 'g-shelf-views', 'h-fullscreen'] as const
type Clip = (typeof CLIPS)[number]

const args = {
  device: { type: 'string', description: 'adb serial of the emulator (default: the one running)' },
  'no-build': { type: 'boolean', description: 'Install the newest existing build' },
} as const

const sleep = (ms: number) => new Promise((resolve) => setTimeout(resolve, ms))

async function capture(cmd: string[]): Promise<{ code: number; stdout: string; stderr: string }> {
  const proc = Bun.spawn(cmd, { stdin: 'ignore', stdout: 'pipe', stderr: 'pipe' })
  const [stdout, stderr] = await Promise.all([new Response(proc.stdout).text(), new Response(proc.stderr).text()])
  return { code: await proc.exited, stdout, stderr }
}

async function must(cmd: string[]): Promise<string> {
  const { code, stdout, stderr } = await capture(cmd)
  if (code !== 0) throw new Error(`${cmd.join(' ')} exited with ${code}: ${(stderr || stdout).trim()}`)
  return stdout
}

/** `a` or `a-taping` names a-taping. */
function parseClips(asked: string[]): Clip[] {
  if (asked.length === 0) return [...CLIPS]
  return asked.map((name) => {
    const clip = CLIPS.find((c) => c === name || c.split('-')[0] === name)
    if (clip === undefined) throw new KitError(`kit promo record takes these clips: ${CLIPS.join(', ')}`, 'kit promo record --help', ExitCode.usage)
    return clip
  })
}

async function emulator(flag: string | undefined): Promise<string> {
  if (flag !== undefined && flag !== '') return flag
  const running = (await must(['adb', 'devices']))
    .split('\n')
    .map((line) => line.split('\t'))
    .filter(([serial, state]) => serial?.startsWith('emulator-') && state === 'device')
    .map(([serial]) => serial as string)
  if (running.length !== 1) {
    throw new KitError(
      running.length === 0 ? 'kit promo record needs a running Android emulator' : `${running.length} emulators are running`,
      'Boot the 1344 by 2992 one the store screenshots use: kit device boot android --device kit_pixel_10_pro_xl, or pass --device',
      ExitCode.precondition,
    )
  }
  return running[0] as string
}

/** Waits until the emulator has finished writing `file`: it stops in the background. */
async function finished(file: string): Promise<void> {
  let last = -1
  for (let i = 0; i < 60; i++) {
    await sleep(500)
    const size = await stat(file).then((s) => s.size, () => -1)
    if (size > 0 && size === last) {
      const probe = await capture(['ffprobe', '-v', 'error', '-show_entries', 'format=duration', '-of', 'csv=p=0', file])
      if (probe.code === 0 && probe.stdout.trim() !== '') return
    }
    last = size
  }
  throw new Error(`the emulator did not finish writing ${file}`)
}

/** Duration, size and frames a second, as ffprobe reads them from the file. */
async function measure(file: string): Promise<{ seconds: number; width: number; height: number; fps: number }> {
  const out = await must([
    'ffprobe', '-v', 'error', '-select_streams', 'v', '-count_frames',
    '-show_entries', 'stream=width,height,nb_read_frames:format=duration', '-of', 'json', file,
  ])
  const json = JSON.parse(out) as { streams: { width: number; height: number; nb_read_frames: string }[]; format: { duration: string } }
  const stream = json.streams[0]
  const seconds = Number(json.format.duration)
  return { seconds, width: stream?.width ?? 0, height: stream?.height ?? 0, fps: Number(stream?.nb_read_frames ?? 0) / seconds }
}

/** One recording at a time, started and stopped by the flow through record.js. */
class Recorder {
  private current: { clip: string; webm: string; turns: number } | undefined
  private size: { width: number; height: number } | undefined
  /** Each clip's WebM, and the quarter turns the display was at when it started. */
  readonly done = new Map<string, { webm: string; turns: number }>()

  constructor(
    private readonly device: string,
    private readonly tmp: string,
  ) {}

  async start(clip: string): Promise<void> {
    if (this.current !== undefined) await this.abort()
    const webm = path.join(this.tmp, `${clip}.webm`)
    await rm(webm, { force: true })
    // The emulator records its display as it is built, upright, whichever way the app has turned it.
    const window = await must(['adb', '-s', this.device, 'shell', 'dumpsys', 'window', 'displays'])
    const turns = Number(/mCurrentRotation=ROTATION_(\d+)/.exec(window)?.[1] ?? 0) / 90
    const reply = await must(['adb', '-s', this.device, 'emu', 'screenrecord', 'start', '--fps', '60', '--bit-rate', '25M', webm])
    if (!reply.includes('OK')) throw new Error(`the emulator did not start recording: ${reply.trim()}`)
    this.current = { clip, webm, turns }
    for (let i = 0; i < 40 && !(await Bun.file(webm).exists()); i++) await sleep(50)
    await sleep(STILL_MS)
  }

  async stop(clip: string): Promise<void> {
    if (this.current?.clip !== clip) throw new Error(`${clip} is not recording`)
    await sleep(STILL_MS)
    await must(['adb', '-s', this.device, 'emu', 'screenrecord', 'stop'])
    await finished(this.current.webm)
    this.done.set(clip, { webm: this.current.webm, turns: this.current.turns })
    this.current = undefined
  }

  /**
   * A tap, or a press held for `ms`, at `x`% and `y`% of the screen, sent from here with `adb shell
   * input`. On a moving screen a Maestro tap waits seconds for a still one, before and after, and a
   * Maestro swipe as long again, so the pace of a clip would be Maestro's and not the flow's.
   */
  async touch(x: number, y: number, ms: number): Promise<void> {
    if (!(x >= 0 && x <= 100 && y >= 0 && y <= 100)) throw new Error(`no point at ${x}%, ${y}%`)
    if (this.size === undefined) {
      const out = await must(['adb', '-s', this.device, 'shell', 'wm', 'size'])
      const found = /(\d+)x(\d+)\s*$/.exec(out.trim())
      if (found === null) throw new Error(`no display size in: ${out.trim()}`)
      this.size = { width: Number(found[1]), height: Number(found[2]) }
    }
    const size = this.size
    const px = String(Math.round((size.width * x) / 100))
    const py = String(Math.round((size.height * y) / 100))
    const input = ms > 0 ? ['swipe', px, py, px, py, String(ms)] : ['tap', px, py]
    await must(['adb', '-s', this.device, 'shell', 'input', ...input])
  }

  /** Stops a recording the flow left running, when it failed, and throws it away. */
  async abort(): Promise<void> {
    if (this.current === undefined) return
    await capture(['adb', '-s', this.device, 'emu', 'screenrecord', 'stop'])
    this.current = undefined
  }
}

function serve(recorder: Recorder, log: KitContext['log'], verbose: boolean): { stop: () => void } {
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
          const at = (name: string) => Number(url.searchParams.get(name))
          await recorder.touch(at('x'), at('y'), url.pathname === '/hold' ? Math.min(at('ms'), 20_000) : 0)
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
 * H.264 at a quality no one sees through, keeping the emulator's frame times, turned the way the
 * display was: a quarter turn back for each quarter turn of the display.
 */
async function encode(webm: string, turns: number, mp4: string): Promise<void> {
  const turn = [[], ['-vf', 'transpose=cclock'], ['-vf', 'hflip,vflip'], ['-vf', 'transpose=clock']][turns % 4] ?? []
  await must([
    'ffmpeg', '-y', '-loglevel', 'error', '-i', webm, ...turn,
    '-fps_mode', 'passthrough', '-c:v', 'libx264', '-preset', 'slow', '-crf', '14', '-pix_fmt', 'yuv420p',
    '-movflags', '+faststart', '-an', mp4,
  ])
}

export default defineCommand({
  description: 'Record the promo film screen footage on the Android emulator, into mobile/maestro/recordings/android',
  group: 'Develop',
  args,
  examples: [
    'kit promo record                  # every clip, a-taping to h-fullscreen',
    'kit promo record a c              # some clips, by letter or by name',
    'kit promo record b --no-build',
  ].join('\n'),
  async run(ctx: KitContext<typeof args>) {
    if (ctx.root === undefined) throw new KitError('No kit.config.ts found', 'Run `kit promo record` inside the repo', ExitCode.config)
    const root = ctx.root
    const clips = parseClips(ctx.positionals)
    if (Bun.which('ffmpeg') === null || Bun.which('ffprobe') === null) {
      throw new KitError('kit promo record needs ffmpeg and ffprobe on PATH', 'brew install ffmpeg', ExitCode.precondition)
    }
    if (ctx.flags.dryRun) {
      for (const clip of clips) ctx.log.step(`kit qa android --suite promo-${clip}, recording to ${OUT_DIR}/${clip}.mp4`)
      return
    }
    const device = await emulator(ctx.args.device)
    // Fullscreen hides the system bars, and the first time it does Android explains how to bring
    // them back in a dialog over the picture. Marked as seen, it never comes.
    await must(['adb', '-s', device, 'shell', 'settings', 'put', 'secure', 'immersive_mode_confirmations', 'confirmed'])
    // The emulator's screen reports itself as a stylus too, so the first tap in a text field brings up
    // the keyboard's "Try out your stylus" over the label maker. With handwriting off it never does.
    await must(['adb', '-s', device, 'shell', 'settings', 'put', 'secure', 'stylus_handwriting_enabled', '0'])

    const tmp = await mkdtemp(path.join(os.tmpdir(), 'pocketvcr-record-'))
    const recorder = new Recorder(device, tmp)
    const server = serve(recorder, ctx.log, ctx.flags.verbose)
    const failed: Clip[] = []
    const written: { clip: Clip; file: string; seconds: number; width: number; height: number; fps: number }[] = []
    try {
      await mkdir(path.join(root, OUT_DIR), { recursive: true })
      for (const [i, clip] of clips.entries()) {
        ctx.log.step(`clip ${clip}`)
        process.exitCode = undefined
        await ctx.builtin('qa', {
          positionals: ['android'],
          args: { suite: `promo-${clip}`, device, 'no-build': ctx.args['no-build'] === true || i > 0 },
        })
        await recorder.abort()
        const recorded = recorder.done.get(clip)
        if (process.exitCode !== undefined && process.exitCode !== 0) {
          failed.push(clip)
          continue
        }
        if (recorded === undefined) {
          ctx.log.error(`promo-${clip} passed but recorded nothing`, 'The flow must run subflows/record.js with MARK start and stop')
          failed.push(clip)
          continue
        }
        const file = `${OUT_DIR}/${clip}.mp4`
        await encode(recorded.webm, recorded.turns, path.join(root, file))
        written.push({ clip, file, ...(await measure(path.join(root, file))) })
      }
    } finally {
      await recorder.abort()
      server.stop()
      await rm(tmp, { recursive: true, force: true })
    }

    process.exitCode = failed.length > 0 ? ExitCode.failed : undefined
    if (ctx.flags.json) {
      process.stdout.write(`${JSON.stringify({ device, files: written, failed })}\n`)
      return
    }
    for (const w of written) {
      ctx.log.success(`${w.file}: ${w.seconds.toFixed(1)} s, ${w.width}x${w.height}, ${w.fps.toFixed(1)} fps`)
    }
    if (failed.length > 0) ctx.log.error(`Not recorded: ${failed.join(', ')}`, 'Maestro output: mobile/maestro/output/android-promo-<clip>')
  },
})
