// `kit promo` renders the promo film to MP4, from brand/promo/landscape.html and portrait.html, into
// build/promo. The film is a pure function of a time (brand/promo/promo.css), so this serves the
// repo over local http (headless Chrome drops @font-face fetches on file://), opens the page in one
// headless Chrome, sets the time and takes a screenshot for every frame, and pipes the frames to
// ffmpeg. It drives Chrome over its DevTools protocol itself: `kit shots pages` takes one picture
// of a page, and a film is 900 of them from the same page.
//
// The phones in the film play clips cut from the screen recordings `kit promo record` makes
// (mobile/maestro/recordings). Before rendering, this cuts each recording to the window
// ANDROID_CLIPS or IOS_CLIPS names, into build/promo/clips, where the pages look for it. A clip the film plays over
// fewer seconds than its window lasts plays faster: the page spreads it over the time its phone
// has (brand/promo/promo.js). With no recording, a phone shows its still.
//
// The music is laid under the film from its first beat. The scenes are cut to its bars in
// brand/promo/promo.css. This only mixes it in.
import { defineCommand, ExitCode, type KitContext, KitError, requireProject, requireTools } from '@jordond/kit'
import { copyFile, mkdir, mkdtemp, rm } from 'node:fs/promises'
import os from 'node:os'
import path from 'node:path'

const DURATION = 30
const DEFAULT_FPS = 30
const OUT_DIR = 'build/promo'
const CUTS = {
  landscape: { file: 'brand/promo/landscape.html', width: 1920, height: 1080 },
  portrait: { file: 'brand/promo/portrait.html', width: 1080, height: 1920 },
  // The App Store's app preview: Apple's size for the 6.9 inch iPhone, footage of the iOS app only.
  appstore: { file: 'brand/promo/appstore.html', width: 886, height: 1920 },
} as const
type CutName = keyof typeof CUTS
const CUT_NAMES = Object.keys(CUTS) as CutName[]

/**
 * A clip's window, in seconds of its source. The source is the recording of the clip's name unless
 * `source` names another file, from the repo's root, and `crop` (ffmpeg's w:h:x:y) keeps one part
 * of the frame.
 */
type Windows = Record<string, { from: number; to: number; source?: string; crop?: string }>
/**
 * The part of each Android recording the film plays, in seconds of the recording.
 */
const ANDROID_CLIPS: Windows = {
  // "Shelve it" on yellow, the reel, the name written, the tape into its sleeve, the sleeve on the shelf.
  'a-taping': { from: 3.0, to: 7.0 },
  // The sleeve tapped, the tape into the deck, the blue loading screen, PLAY over the picture.
  'b-insert': { from: 0.8, to: 7.0 },
  // Fast forward at 3x, held at 7x, back to 3x, then rewind.
  'c-search': { from: 0.8, to: 6.8 },
  // The sheet open on VHS, then Betamax, Hi8, CCTV, and the glass off and on.
  'd-picture': { from: 1.5, to: 7.0 },
  // After the name is typed and the keyboard has gone: two tape colours, the Horror sleeve, a sticker.
  'e-label': { from: 7.0, to: 12.2 },
  // Play and counter picked, Make a copy, the striped bar, Copy's ready. The share sheet after it is Android's, not the app's.
  'f-export': { from: 1.2, to: 10.2 },
  // Sleeves, then spines, then the grid.
  'g-shelf-views': { from: 0.3, to: 3.7 },
  // The before of the before and after: Lake weekend's video as the phone has it, from its first frame.
  'lake-original': { from: 0, to: 3.3, source: 'mobile/fixtures/shelf/videos/lake.mp4' },
  // The after: the television alone, cut from the insert. The tracking settles, then PLAY over the
  // same frames.
  'tv-lake': { from: 6.0, to: 9.3, source: 'mobile/maestro/recordings/android/b-insert.mp4', crop: '1300:1150:22:620' },
}
/**
 * The same of each iOS recording. The two are recorded apart, so a moment is at another time in each.
 */
const IOS_CLIPS: Windows = {
  // The clip picked, the taping, the sleeve onto the shelf, "New".
  'a-taping': { from: 1.8, to: 5.6 },
  // The sleeve tapped, the tape into the deck, the loading screen, PLAY over the picture.
  'b-insert': { from: 0.5, to: 6.3 },
  // Fast forward at 3x, held at 7x, back to 3x, then rewind.
  'c-search': { from: 0.6, to: 7.0 },
  // The sheet open on VHS, then Betamax, Hi8, CCTV, and the glass off.
  'd-picture': { from: 2.6, to: 8.4 },
  // After the name is typed: the tape colour from teal to ink, then the Horror sleeve. The typing is
  // left out with the keyboard, and so is the edit menu iOS shows over the field until 8.5, when the
  // tap on teal sends it away. It ends before the scroll to the stickers at 12.2, which slides the
  // title under the status bar.
  'e-label': { from: 8.6, to: 12.1 },
  // Play and counter picked, Make a copy, the striped bar, Copy's ready. The bar takes 11 seconds here.
  'f-export': { from: 1.2, to: 14.8 },
  // Sleeves, then spines, then the grid.
  'g-shelf-views': { from: 0.4, to: 3.8 },
}

/**
 * The footage a cut plays: where its recordings are, where its clips go, how wide they are cut
 * (the widest a phone in the cut shows them, or the frame for the App Store's), and the windows.
 */
const FOOTAGE = {
  android: {
    recordings: 'mobile/maestro/recordings/android',
    clips: `${OUT_DIR}/clips`,
    width: 720,
    windows: ANDROID_CLIPS,
  },
  ios: { recordings: 'mobile/maestro/recordings/ios', clips: `${OUT_DIR}/clips/ios`, width: 886, windows: IOS_CLIPS },
} as const
type Platform = keyof typeof FOOTAGE
const PLATFORM: Record<CutName, Platform> = { landscape: 'android', portrait: 'android', appstore: 'ios' }

/**
 * The music (brand/promo/music/README.md), and how long before the end its fade starts.
 */
const MUSIC = 'brand/promo/music/oldskool.mp3'
const FADE = 1.2

const MAC_CHROME = '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome'
const CHROME_NAMES = ['google-chrome', 'google-chrome-stable', 'chromium', 'chromium-browser']

const TYPES: Record<string, string> = {
  '.html': 'text/html; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.png': 'image/png',
  '.svg': 'image/svg+xml',
  '.ttf': 'font/ttf',
  '.mp4': 'video/mp4',
}

const args = {
  fps: { type: 'number', description: `Frames a second (default ${DEFAULT_FPS})` },
} as const

async function findChrome(): Promise<string> {
  const set = process.env.KIT_CHROME
  if (set !== undefined && set !== '') return set
  if (await Bun.file(MAC_CHROME).exists()) return MAC_CHROME
  for (const name of CHROME_NAMES) {
    const found = Bun.which(name)
    if (found !== null) return found
  }
  throw new KitError(
    'kit promo needs Chrome or Chromium',
    'Install Google Chrome, or set KIT_CHROME to a Chrome or Chromium binary',
    ExitCode.precondition,
  )
}

/**
 * Serves the files under `root` on a free local port, to this machine only.
 */
function serve(root: string): { url: string; stop: () => void } {
  const server = Bun.serve({
    hostname: '127.0.0.1',
    port: 0,
    async fetch(request) {
      const file = path.join(root, decodeURIComponent(new URL(request.url).pathname))
      if (file !== root && !file.startsWith(root + path.sep)) return new Response('Not found', { status: 404 })
      const body = Bun.file(file)
      if (!(await body.exists())) return new Response('Not found', { status: 404 })
      const type = TYPES[path.extname(file)] ?? 'application/octet-stream'
      // Chrome seeks a video only when the server answers byte ranges.
      const range = /^bytes=(\d+)-(\d*)$/.exec(request.headers.get('range') ?? '')
      if (range === null) return new Response(body, { headers: { 'content-type': type, 'accept-ranges': 'bytes' } })
      const start = Number(range[1])
      const end = range[2] === '' ? body.size - 1 : Math.min(Number(range[2]), body.size - 1)
      return new Response(body.slice(start, end + 1), {
        status: 206,
        headers: {
          'content-type': type,
          'accept-ranges': 'bytes',
          'content-range': `bytes ${start}-${end}/${body.size}`,
        },
      })
    },
  })
  return { url: `http://127.0.0.1:${server.port}`, stop: () => void server.stop(true) }
}

type Reply = { id?: number; result?: Record<string, unknown>; error?: { message: string }; method?: string }

/**
 * One headless Chrome and a DevTools connection to it.
 */
class Browser {
  private next = 1
  private readonly waiting = new Map<
    number,
    { resolve: (value: Record<string, unknown>) => void; reject: (error: Error) => void }
  >()
  private readonly events = new Map<string, () => void>()

  private constructor(
    private readonly proc: Bun.Subprocess,
    private readonly socket: WebSocket,
  ) {
    socket.addEventListener('message', (event) => {
      const reply = JSON.parse(String(event.data)) as Reply
      if (reply.id !== undefined) {
        const call = this.waiting.get(reply.id)
        this.waiting.delete(reply.id)
        if (reply.error !== undefined) call?.reject(new Error(reply.error.message))
        else call?.resolve(reply.result ?? {})
      } else if (reply.method !== undefined) {
        const heard = this.events.get(reply.method)
        this.events.delete(reply.method)
        heard?.()
      }
    })
  }

  static async launch(chrome: string, profile: string): Promise<Browser> {
    const proc = Bun.spawn(
      [
        chrome,
        '--headless=new',
        '--remote-debugging-port=0',
        `--user-data-dir=${profile}`,
        '--no-first-run',
        '--hide-scrollbars',
        '--force-device-scale-factor=1',
        '--force-color-profile=srgb',
        'about:blank',
      ],
      { stdin: 'ignore', stdout: 'ignore', stderr: 'pipe' },
    )
    // Chrome prints the address of its DevTools socket on stderr once it listens.
    const reader = (proc.stderr as ReadableStream<Uint8Array>).getReader()
    const decoder = new TextDecoder()
    let heard = ''
    let address: string | undefined
    while (address === undefined) {
      const { value, done } = await reader.read()
      if (done) throw new KitError(`Chrome exited before it listened: ${heard.trim()}`, undefined, ExitCode.failed)
      heard += decoder.decode(value, { stream: true })
      address = /DevTools listening on (ws:\/\/\S+)/.exec(heard)?.[1]
    }
    reader.releaseLock()
    const socket = new WebSocket(address)
    await new Promise<void>((resolve, reject) => {
      socket.addEventListener('open', () => resolve(), { once: true })
      socket.addEventListener('error', () => reject(new Error('cannot reach Chrome')), { once: true })
    })
    return new Browser(proc, socket)
  }

  send(method: string, params: Record<string, unknown> = {}, sessionId?: string): Promise<Record<string, unknown>> {
    const id = this.next++
    return new Promise((resolve, reject) => {
      this.waiting.set(id, { resolve, reject })
      this.socket.send(JSON.stringify({ id, method, params, sessionId }))
    })
  }

  /**
   * Resolves the next time Chrome sends `method`. Ask before the call that causes it.
   */
  once(method: string): Promise<void> {
    return new Promise((resolve) => this.events.set(method, resolve))
  }

  async close(): Promise<void> {
    this.socket.close()
    this.proc.kill()
    await this.proc.exited
  }
}

/**
 * Cuts each recording there is to its window, into build/promo/clips, and removes a clip whose
 * recording has gone. Every frame is a key frame, so Chrome can show any of them at once, and the
 * frames are evenly spaced at 60 a second, which the recordings' are not. Returns the clips cut.
 */
async function cutClips(root: string, platform: Platform): Promise<{ cut: string[]; missing: string[] }> {
  const { recordings, clips, width, windows } = FOOTAGE[platform]
  await mkdir(path.join(root, clips), { recursive: true })
  const missing: string[] = []
  const cut: string[] = []
  for (const [name, { from, to, source: file, crop }] of Object.entries(windows)) {
    const source = path.join(root, file ?? path.join(recordings, `${name}.mp4`))
    const out = path.join(root, clips, `${name}.mp4`)
    if (!(await Bun.file(source).exists())) {
      await rm(out, { force: true })
      missing.push(name)
      continue
    }
    const proc = Bun.spawn(
      [
        'ffmpeg',
        ...['-y', '-loglevel', 'error'],
        ...['-ss', String(from), '-t', String(to - from), '-i', source],
        ...['-an', '-vf', `${crop === undefined ? '' : `crop=${crop},`}fps=60,scale=${width}:-2`],
        ...['-c:v', 'libx264', '-g', '1', '-crf', '14', '-pix_fmt', 'yuv420p', '-movflags', '+faststart'],
        out,
      ],
      { stdin: 'ignore', stdout: 'ignore', stderr: 'pipe' },
    )
    const stderr = await new Response(proc.stderr).text()
    const code = await proc.exited
    if (code !== 0)
      throw new KitError(`ffmpeg exited with ${code} on ${name}: ${stderr.trim()}`, undefined, ExitCode.failed)
    cut.push(name)
  }
  return { cut, missing }
}

async function render(
  browser: Browser,
  origin: string,
  name: CutName,
  fps: number,
  out: string,
  music: string | undefined,
  progress: (done: number, total: number) => void,
): Promise<void> {
  const cut = CUTS[name]
  const { targetId } = await browser.send('Target.createTarget', { url: 'about:blank' })
  const { sessionId } = await browser.send('Target.attachToTarget', { targetId, flatten: true })
  const session = String(sessionId)
  const page = (method: string, params: Record<string, unknown> = {}) => browser.send(method, params, session)

  await page('Emulation.setDeviceMetricsOverride', {
    width: cut.width,
    height: cut.height,
    deviceScaleFactor: 1,
    mobile: false,
  })
  await page('Page.enable')
  const loaded = browser.once('Page.loadEventFired')
  await page('Page.navigate', { url: `${origin}/${cut.file}?t=0` })
  await loaded
  await page('Runtime.evaluate', { expression: 'window.ready.then(() => true)', awaitPromise: true })

  // x264 at a quality no one sees through, in the 4:2:0 every player takes, with the index at the
  // front so it starts playing before it has all arrived.
  const ffmpeg = Bun.spawn(
    [
      'ffmpeg',
      ...['-y', '-loglevel', 'error'],
      ...['-f', 'image2pipe', '-framerate', String(fps), '-c:v', 'png', '-i', '-'],
      // The music from its first beat, at YouTube's loudness, faded out at the end.
      ...(music === undefined
        ? []
        : [
            ...['-i', music, '-map', '0:v', '-map', '1:a'],
            ...['-af', `loudnorm=I=-14:TP=-1.5:LRA=11,afade=t=out:st=${DURATION - FADE}:d=${FADE}`],
            ...['-c:a', 'aac', '-b:a', '192k', '-ar', '48000'],
          ]),
      ...['-c:v', 'libx264', '-preset', 'slow', '-crf', '16', '-pix_fmt', 'yuv420p'],
      ...['-t', String(DURATION), '-movflags', '+faststart'],
      out,
    ],
    { stdin: 'pipe', stdout: 'ignore', stderr: 'pipe' },
  )
  const total = DURATION * fps
  for (let frame = 0; frame < total; frame++) {
    await page('Runtime.evaluate', { expression: `window.seek(${frame / fps}).then(() => true)`, awaitPromise: true })
    const shot = await page('Page.captureScreenshot', { format: 'png', optimizeForSpeed: true })
    void ffmpeg.stdin.write(Buffer.from(String(shot.data), 'base64'))
    await ffmpeg.stdin.flush()
    progress(frame + 1, total)
  }
  await ffmpeg.stdin.end()
  const stderr = await new Response(ffmpeg.stderr).text()
  const code = await ffmpeg.exited
  if (code !== 0) throw new KitError(`ffmpeg exited with ${code}: ${stderr.trim()}`, undefined, ExitCode.failed)
  await browser.send('Target.closeTarget', { targetId })
}

export default defineCommand({
  description: 'Render the promo film from brand/promo to MP4, in build/promo',
  group: 'Develop',
  args,
  examples: [
    'kit promo                 # both cuts',
    'kit promo portrait        # one cut: landscape, portrait or appstore',
    'kit promo --fps 60',
    'kit promo --dry-run       # render them, write nothing',
  ].join('\n'),
  async run(ctx: KitContext<typeof args>) {
    const root = requireProject(ctx).root
    const asked = ctx.positionals
    const unknown = asked.filter((name) => !(CUT_NAMES as readonly string[]).includes(name))
    if (unknown.length > 0) {
      throw new KitError(`kit promo takes these cuts: ${CUT_NAMES.join(', ')}`, 'kit promo --help', ExitCode.usage)
    }
    const cuts = asked.length > 0 ? (asked as CutName[]) : CUT_NAMES
    const fps = typeof ctx.args.fps === 'number' && ctx.args.fps > 0 ? Math.round(ctx.args.fps) : DEFAULT_FPS
    requireTools('kit promo', [{ name: 'ffmpeg' }])
    const chrome = await findChrome()
    const quiet = ctx.flags.json || !process.stderr.isTTY

    const tmp = await mkdtemp(path.join(os.tmpdir(), 'pocketvcr-promo-'))
    const clips: Record<string, string[]> = {}
    for (const platform of new Set(cuts.map((cut) => PLATFORM[cut]))) {
      const { cut, missing } = await cutClips(root, platform)
      clips[platform] = cut
      if (missing.length > 0 && !ctx.flags.json) {
        ctx.log.warn(
          `no ${platform} recording for ${missing.join(', ')}: the film shows their stills (kit promo record)`,
        )
      }
    }
    const music = (await Bun.file(path.join(root, MUSIC)).exists()) ? path.join(root, MUSIC) : undefined
    if (music === undefined && !ctx.flags.json) ctx.log.warn(`no ${MUSIC}: the film is silent`)
    const server = serve(root)
    const written: { cut: CutName; file: string; bytes: number }[] = []
    try {
      const browser = await Browser.launch(chrome, path.join(tmp, 'chrome'))
      try {
        for (const cut of cuts) {
          const staged = path.join(tmp, `${cut}.mp4`)
          await render(browser, server.url, cut, fps, staged, music, (done, total) => {
            if (!quiet) process.stderr.write(`\r${cut}: frame ${done} of ${total}`)
          })
          if (!quiet) process.stderr.write('\r\x1b[K')
          const file = `${OUT_DIR}/pocketvcr-promo-${cut}.mp4`
          if (!ctx.flags.dryRun) {
            await mkdir(path.join(root, OUT_DIR), { recursive: true })
            await copyFile(staged, path.join(root, file))
          }
          written.push({ cut, file, bytes: Bun.file(staged).size })
        }
      } finally {
        await browser.close()
      }
    } finally {
      server.stop()
      await rm(tmp, { recursive: true, force: true })
    }

    if (ctx.flags.json) {
      process.stdout.write(
        `${JSON.stringify({ fps, seconds: DURATION, written: !ctx.flags.dryRun, clips, files: written })}\n`,
      )
      return
    }
    const verb = ctx.flags.dryRun ? 'would write' : 'wrote'
    for (const { file, bytes } of written) ctx.log.success(`${verb} ${file} (${(bytes / 1024 / 1024).toFixed(1)} MB)`)
  },
})
