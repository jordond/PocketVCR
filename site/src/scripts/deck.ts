// Runs the hero's deck: four working keys, the footage as the tape, and the display, the key
// lights, the lid and the cassette, which all follow the mode. The words are the app's
// (PlayerCopy.kt: the on-screen display, and `deck_status`, the mode and the tape speed). The noise
// bars for pause and for picture search at 7x come from NoiseBars.kt, and the hubs from
// ReelMotion.kt. The tape opens on the rewind logo (ident.ts): on load, after a tape goes in, and
// on play from a stop at its start.

import { cassetteView } from './cassette'
import { Motion, span, swing } from './curves'
import { IdentEnd, identOf } from './ident'
import { loop, paintNoise, reducedMotion, set, text, whileOnScreen } from './motion'
import { NoiseBars } from './noise'
import { ReelMotion, TapeReels } from './reels'

type Mode = 'ident' | 'play' | 'pause' | 'ff' | 'rew' | 'stop' | 'ejecting' | 'out' | 'loading'
type Key = 'rewind' | 'play' | 'fastForward' | 'eject'

/**
 * Picture search rate, in both directions.
 */
const SearchRate = 7
/**
 * Interval between rewind steps. A rewind is a stepped seek, about 15 a second, because a video
 * element cannot play backwards.
 */
const SeekEvery = 1 / 15
const EjectSeconds = 0.5
const LoadSeconds = 0.9
const WobbleLoop = 3200
const PushLoop = 600

/**
 * `osd_*`: words the television writes at its top left.
 */
const osdWords: Record<Mode, string> = {
  ident: '',
  play: 'PLAY',
  pause: 'PAUSE',
  ff: `▶︎▶︎ x${SearchRate}`,
  rew: `◀︎◀︎ x${SearchRate}`,
  stop: 'STOP',
  ejecting: 'EJECT',
  out: '',
  loading: 'LOADING',
}

/**
 * Transport word for each mode. `deck_status` writes it before the tape speed.
 */
const transportWords: Record<Mode, string | null> = {
  ident: 'PLAY',
  play: 'PLAY',
  pause: 'PAUSE',
  ff: 'FF',
  rew: 'REW',
  stop: 'STOP',
  ejecting: 'EJECT',
  out: null,
  loading: 'LOADING',
}

/**
 * Ports `Duration.toCounter`: h:mm:ss.
 */
const counter = (seconds: number): string => {
  const whole = Math.max(0, Math.floor(seconds))
  const mm = String(Math.floor(whole / 60) % 60).padStart(2, '0')
  const ss = String(whole % 60).padStart(2, '0')
  return `${Math.floor(whole / 3600)}:${mm}:${ss}`
}

export function startDeck(root: HTMLElement): void {
  const video = root.querySelector<HTMLVideoElement>('[data-footage]')
  const tube = root.querySelector<HTMLElement>('[data-tube]')
  const deck = root.querySelector<HTMLElement>('[data-deck]')
  if (!video || !tube || !deck) return
  const noise = tube.querySelector<SVGGElement>('[data-noise]')
  const blue = tube.querySelector('[data-blue]')
  const osd = (corner: string) => [
    tube.querySelector(`[data-osd="${corner}"]`),
    tube.querySelector(`[data-osd-shadow="${corner}"]`),
  ]
  const osdTopLeft = osd('top-left')
  const osdTopRight = osd('top-right')
  const osdBottomLeft = osd('bottom-left')
  const status = deck.querySelector('[data-status]')
  const readout = deck.querySelector('[data-counter]')
  const ring = [...deck.querySelectorAll('[data-ring]')]
  const tapeLights = deck.querySelector('[data-tape-lights]')
  const tapeLight = deck.querySelector('[data-tape-light]')
  const lid = deck.querySelector('[data-lid]')
  const seated = deck.querySelector('[data-seated]')
  const empty = deck.querySelector('[data-empty]')
  const hover = deck.querySelector<SVGSVGElement>('svg.hover')
  const inWell = deck.querySelector<SVGSVGElement>('[data-seated] svg')
  const sticker = root.querySelector<HTMLElement>('.sticker')
  const announce = root.querySelector('[data-announce]')
  const identCanvas = tube.querySelector<HTMLCanvasElement>('[data-ident]')
  const keys = new Map(
    [...deck.querySelectorAll<HTMLButtonElement>('[data-key]')].map((button) => [button.dataset.key as Key, button]),
  )
  const views = [inWell, hover].flatMap((svg) => (svg ? [cassetteView(svg)] : []))
  const reels = new ReelMotion()
  // Tube size in its own units, for the noise.
  const glass = tube.querySelector('svg.glass')?.getAttribute('viewBox')?.split(' ').map(Number) ?? [0, 0, 548, 411]
  const [, , width = 548, height = 411] = glass
  // Offset shadow for the cassette while it is out of the well: the deck's elevation, in its units.
  const hoverShadow = Number(
    hover
      ?.querySelector('[data-shadow]')
      ?.getAttribute('transform')
      ?.match(/[\d.]+/)?.[0] ?? 0,
  )

  const still = reducedMotion()
  // With reduced motion there is no ident: the tape starts on its poster frame, as before.
  const ident = still || !identCanvas ? null : identOf(identCanvas)
  let identReady = false
  void ident?.ready.then(() => (identReady = true))
  // Frame-clock time when the cut into the footage began. It outlives the ident's mode, because the
  // footage plays under it.
  let cutFrom: number | null = null
  // Plays the ident from the start of the tape, or the footage when there is no ident.
  const fromTheTop: Mode = ident ? 'ident' : 'play'
  // The hubs turn through the ident at play speed while the tape holds at its start, and carry on
  // turning into the footage, or brake on a pause, until the tape has moved off its start.
  let headSpin = false
  const state = { mode: (still ? 'pause' : fromTheTop) as Mode, since: 0, pos: 0, seekAt: 0, last: 0 }
  const go = (mode: Mode) => {
    state.mode = mode
    state.since = 0
    state.seekAt = 0
    const word =
      mode === 'ident' ? 'PocketVCR' : transportWords[mode] ? `${osdWords[mode] || transportWords[mode]}` : null
    text(announce, word ?? 'No tape')
  }

  const press = (key: Key) => {
    const mode = state.mode
    if (mode === 'ejecting' || mode === 'loading') return
    // A key ends the ident, and does what it would while the tape plays.
    ident?.clear()
    cutFrom = null
    if (key === 'eject') return go(mode === 'out' ? 'loading' : 'ejecting')
    if (mode === 'out') return key === 'play' ? go('loading') : undefined
    if (key === 'play') {
      if (mode === 'play' || mode === 'ident') return go('pause')
      return go(mode === 'stop' && state.pos === 0 ? fromTheTop : 'play')
    }
    if (key === 'rewind') return go(mode === 'rew' ? 'play' : 'rew')
    if (key === 'fastForward') return go(mode === 'ff' ? 'play' : 'ff')
  }
  for (const [key, button] of keys) button.addEventListener('click', () => press(key))

  const duration = () => (Number.isFinite(video.duration) && video.duration > 0 ? video.duration : 14)

  const frame = (now: number) => {
    const dt = state.last === 0 ? 0 : Math.min(0.1, (now - state.last) / 1000)
    state.last = now
    state.since += dt
    const mode = state.mode

    // The footage is the tape: play and search run it, rewind steps it back, the rest hold it.
    if (mode === 'play' || mode === 'ff') {
      const rate = mode === 'ff' ? SearchRate : 1
      if (video.playbackRate !== rate) video.playbackRate = rate
      if (video.paused) video.play().catch(() => go('pause'))
    } else if (!video.paused) video.pause()
    // The ident is the head of the tape: the footage waits at its start.
    if (mode === 'ident' && video.currentTime !== 0) video.currentTime = 0
    if (mode === 'rew') {
      state.pos = Math.max(0, state.pos - dt * SearchRate)
      if (state.since - state.seekAt >= SeekEvery || state.pos === 0) {
        video.currentTime = state.pos
        state.seekAt = state.since
      }
      if (state.pos === 0) go('stop')
    } else state.pos = video.currentTime || 0
    if (mode === 'ejecting' && state.since >= EjectSeconds) go('out')
    if (mode === 'loading' && state.since >= LoadSeconds) go(fromTheTop)

    // Until the display face has loaded the ident holds at its start, a starfield with no logo, so
    // the word never draws in a fallback face. At the cut the footage starts under it.
    if (ident && state.mode === 'ident') {
      if (!identReady) state.since = 0
      if (ident.draw(state.since * 1000, now) !== 'ident') {
        cutFrom = now
        go('play')
      }
    } else if (ident && cutFrom !== null && ident.draw(IdentEnd + (now - cutFrom), now) === 'done') cutFrom = null

    draw(now)
  }

  const draw = (now: number) => {
    const { mode, since } = state
    // The well: the lid opens and the tape lifts out on eject. It drops in and the lid shuts on load.
    let insertion = 1
    let shut = 1
    if (mode === 'ejecting') {
      shut = 1 - span(since, 0, 0.2)
      insertion = 1 - Motion.EaseOut(span(since, 0.2, EjectSeconds))
    } else if (mode === 'out') {
      shut = 0
      insertion = 0
    } else if (mode === 'loading') {
      insertion = Motion.EaseIn(span(since, 0, 0.35))
      shut = span(since, 0.35, 0.65)
    }
    const inTheWell = insertion >= 1
    const loaded = mode !== 'out' && mode !== 'ejecting' && !(mode === 'loading' && since < 0.35)
    const picture = mode === 'play' || mode === 'pause' || mode === 'ff' || mode === 'rew'
    // The ident plays like the tape, on a canvas over the picture.
    const playing = mode === 'play' || mode === 'ident'

    set(lid, 'transform', `scale(1 ${Math.max(0.0001, shut).toFixed(4)})`)
    set(seated, 'visibility', inTheWell ? 'visible' : 'hidden')
    set(empty, 'visibility', inTheWell ? 'hidden' : 'visible')
    if (hover) {
      const lift = 1 - insertion
      hover.style.visibility = inTheWell ? 'hidden' : 'visible'
      hover.style.transform = `translateY(${(-lift * 50).toFixed(2)}%) scale(${(1 + 0.12 * lift).toFixed(4)})`
      views[1]?.shadow(hoverShadow * lift)
    }

    const played = Math.min(1, state.pos / duration())
    if (mode === 'ident') headSpin = true
    else if (played > 0 || (mode !== 'play' && mode !== 'pause')) headSpin = false
    if (headSpin) {
      // One second of play at the start of the tape, each second, or none while paused.
      const running = mode === 'pause' ? 0 : 1
      const second = 1 / duration()
      const supply = running * TapeReels.supplyTurns(second, duration())
      const takeUp = running * TapeReels.takeUpTurns(second, duration())
      reels.spin(now, supply, takeUp, played, duration())
    } else reels.advance(now, played, duration(), !still)
    for (const view of views) view.reels(played, reels.supplyTurns, reels.takeUpTurns, still ? 0 : reels.blur)

    // Television.
    const bars =
      mode === 'pause'
        ? NoiseBars.Pause
        : mode === 'ff'
          ? NoiseBars.search(SearchRate)
          : mode === 'rew'
            ? NoiseBars.search(-SearchRate)
            : null
    if (noise) paintNoise(noise, bars, width, height, still ? 0 : now)
    set(blue, 'visibility', picture || mode === 'ident' ? 'hidden' : 'visible')
    for (const node of osdTopLeft) text(node, osdWords[mode])
    for (const node of osdTopRight) text(node, picture ? 'SP' : '')
    for (const node of osdBottomLeft) text(node, picture ? counter(state.pos) : '')
    set(
      tube,
      'aria-label',
      mode === 'ident'
        ? 'The television showing the PocketVCR logo'
        : picture
          ? 'The television playing a home video of a mountain lake, with the look of a VHS tape'
          : 'The television showing a blue screen',
    )

    // Display.
    const word = transportWords[mode]
    text(status, word ? `${word} SP` : '')
    text(readout, loaded ? counter(state.pos) : '12:00')
    readout?.classList.toggle('unset', !loaded)
    set(tapeLights, 'opacity', inTheWell ? '1' : '0.14')
    set(tapeLight, 'fill', inTheWell ? '#5ef2d6' : '#3d3d46')
    const run = playing ? 1600 : mode === 'ff' || mode === 'rew' ? 400 : null
    const head = run === null || still ? null : Math.min(7, Math.floor(loop(now, run) * 8)) * (mode === 'rew' ? -1 : 1)
    ring.forEach((segment, i) => {
      const lit = inTheWell && (head === null || (((i - head) % 8) + 8) % 8 < 3)
      set(segment, 'opacity', lit ? '1' : '0.14')
    })

    // Keys: the active one stays down with its light on, and blinks while paused.
    const active: Key | null =
      playing || mode === 'pause' ? 'play' : mode === 'ff' ? 'fastForward' : mode === 'rew' ? 'rewind' : null
    for (const [key, button] of keys) {
      const down = key === active
      if (key !== 'eject') set(button, 'aria-pressed', String(down))
      button.querySelector('[data-cap]')?.classList.toggle('down', down)
      const light = button.querySelector('[data-light]')
      light?.classList.toggle('on', down && !(key === 'play' && mode === 'pause'))
      light?.classList.toggle('blinking', down && key === 'play' && mode === 'pause')
      const icon = button.querySelector<SVGGElement>('[data-icon]')
      if (key === 'play') {
        set(button, 'aria-label', playing ? 'Pause' : 'Play')
        set(button.querySelector('[data-glyph="play"]'), 'visibility', playing ? 'hidden' : 'visible')
        set(button.querySelector('[data-glyph="pause"]'), 'visibility', playing ? 'visible' : 'hidden')
        // `blinkingIcon`: a paused play key's icon blinks with its light.
        set(icon, 'opacity', mode === 'pause' && !still && loop(now, Motion.BlinkLoop) >= 0.5 ? '0.35' : '1')
      } else if (key !== 'eject') {
        // `pushingIcon`: a running wind key's icon pushes the way the tape goes.
        const push = down && !still ? (key === 'rewind' ? -1 : 1) * 4 * Math.sin(Math.PI * loop(now, PushLoop)) : 0
        set(icon, 'transform', `translate(${push.toFixed(2)} 0)`)
      }
    }

    if (sticker && !still) sticker.style.setProperty('--wobble', (swing(loop(now, WobbleLoop)) * 8).toFixed(2))
  }

  // The keys work with reduced motion too: the deck runs while it is on screen, and only what
  // decorates it is still.
  // Off screen the footage holds where it is, and plays on when the set is back.
  whileOnScreen(root, frame, () => {
    video.pause()
    state.last = 0
  })
  draw(0)
}
