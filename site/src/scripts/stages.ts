// Runs the three intro stages' loops (IntroStage.kt and IntroIllustrations.kt), each only while
// its stage is on screen. Their badges pop in the first time their card comes into view, as the
// app's do when their card arrives. With reduced motion none of this runs: the page's HTML is
// each stage's rest frame.

import { cassetteView } from './cassette'
import {
  copyFlight,
  DeckLoop,
  gulp,
  lerp,
  Motion,
  pop,
  staggered,
  sway,
  swing,
  TapeWind,
  thumbnailFlight,
} from './curves'
import { loop, paintNoise, set, text, whileOnScreen } from './motion'
import { NoiseBars } from './noise'
import { ReelMotion } from './reels'

const SunburstLoop = 36_000
const TwinkleLoop = 2200
const WobbleLoop = 3200
const BadgeBobLoop = 3000
const BadgeArrivalScale = 0.6
const VideoBeatMillis = 1200
const DeckStepMillis = 1000
const DeckReelLoop = 1600
const FlightLoop = 3600
const TelevisionBobLoop = 4000
const SunLoop = 5000
const HillsLoop = 6000
const CounterLoop = 60_000
/**
 * Theme.spacing.xs: distance things bob.
 */
const Lift = 8

type Frame = (now: number) => void

interface Twinkle {
  x: number
  y: number
  radius: number
  behind: number
}

function stageFrame(stage: HTMLElement): Frame {
  const rays = stage.querySelector('[data-rays]')
  const clockwise = Number(stage.dataset.clockwise ?? 1)
  const twinkles = [...stage.querySelectorAll<SVGPathElement>('[data-twinkle]')].map((node) => ({
    node,
    twinkle: JSON.parse(node.dataset.twinkle ?? '{}') as Twinkle,
  }))
  const badge = stage.querySelector<SVGSVGElement>('[data-badge]')
  const play = badge?.dataset.badge === 'play'
  const tilt = Number(badge?.dataset.tilt ?? 0)
  let arrived = 0
  badge?.style.setProperty('--arrival', '0')

  return (now) => {
    set(rays, 'transform', `rotate(${(loop(now, SunburstLoop) * clockwise * 360).toFixed(2)} 170 170)`)
    for (const { node, twinkle } of twinkles) {
      const grown = swing(staggered(loop(now, TwinkleLoop), twinkle.behind))
      const reach = twinkle.radius * 170 * grown
      set(node, 'visibility', reach > 0.01 ? 'visible' : 'hidden')
      if (reach <= 0.01) continue
      set(
        node,
        'transform',
        `translate(${170 + twinkle.x * 170} ${170 + twinkle.y * 170}) rotate(${((1 - grown) * 45).toFixed(1)}) scale(${reach.toFixed(3)})`,
      )
      set(node, 'stroke-width', ((2 * grown) / reach).toFixed(4))
    }
    if (!badge) return
    if (arrived === 0) arrived = now
    // The play badge arrives a beat after its card (Motion.Slow). A sticker as its card does.
    const since = (now - arrived - (play ? Motion.Slow : 0)) / 1000
    const arrival = pop(since)
    const from = play ? BadgeArrivalScale : Motion.PopFrom
    badge.style.setProperty('--arrival', since <= 0 ? '0' : lerp(from, 1, arrival).toFixed(4))
    if (play) badge.style.setProperty('--bob', (-swing(loop(now, BadgeBobLoop)) * Lift).toFixed(2))
    else badge.style.setProperty('--wobble', (-Math.sign(tilt) * swing(loop(now, WobbleLoop)) * 8).toFixed(2))
  }
}

function pickFrame(stage: HTMLElement): Frame | null {
  const svg = stage.querySelector<SVGSVGElement>('[data-pick]')
  const tape = svg?.querySelector('[data-tape]')
  const cassette = tape?.querySelector('svg')
  if (!svg || !tape || !cassette) return null
  const place = JSON.parse(svg.dataset.pick ?? '{}') as {
    centre: { x: number; y: number }
    width: number
    lift: number
    starts: number[][]
  }
  const thumbs = [...svg.querySelectorAll('[data-thumb]')]
  const view = cassetteView(cassette)
  const reels = new ReelMotion()
  const { x, y } = place.centre

  return (now) => {
    const cycle = loop(now, VideoBeatMillis * TapeWind.Videos)
    const squash = gulp(TapeWind.gulpPhase(cycle))
    const bob = -swing(cycle) * Lift
    set(
      tape,
      'transform',
      `translate(${x} ${(y + bob).toFixed(2)}) scale(${squash.x.toFixed(4)} ${squash.y.toFixed(4)}) translate(${-x} ${-y})`,
    )
    const played = TapeWind.played(cycle)
    // A 30 second tape, so the hubs turn a turn or two for each video (WindRuntime).
    reels.advance(now, played, 30, true)
    view.reels(played, reels.supplyTurns, reels.takeUpTurns, reels.blur)
    view.name(TapeWind.nameWritten(cycle))
    thumbs.forEach((thumb, index) => {
      const flight = thumbnailFlight(staggered(cycle, index / TapeWind.Videos))
      const [fx = 0, fy = 0, ft = 0] = place.starts[index] ?? []
      const tx = fx * flight.reach * place.width
      const ty = (fy * flight.reach - place.lift * flight.lift) * place.width
      set(
        thumb,
        'transform',
        `translate(${(x + tx).toFixed(2)} ${(y + ty).toFixed(2)}) rotate(${(ft * flight.turn).toFixed(2)}) scale(${flight.scale.toFixed(4)})`,
      )
      set(thumb, 'opacity', flight.alpha.toFixed(3))
    })
  }
}

function popFrame(stage: HTMLElement): Frame | null {
  const deck = stage.querySelector<HTMLElement>('[data-deck]')
  if (!deck) return null
  const lid = deck.querySelector('[data-lid]')
  const seatedGroup = deck.querySelector('[data-seated]')
  const empty = deck.querySelector('[data-empty]')
  const inWell = deck.querySelector<SVGSVGElement>('[data-seated] svg')
  const hover = deck.querySelector<SVGSVGElement>('svg.hover')
  const status = deck.querySelector('[data-status]')
  const readout = deck.querySelector('[data-counter]')
  const tapeLight = deck.querySelector('[data-tape-light]')
  // Keys in the tape's order: rewind, play, fast forward, eject.
  const play = deck.querySelectorAll('svg.key')[1]
  const views = [inWell, hover].flatMap((svg) => (svg ? [cassetteView(svg)] : []))
  const hoverShadow = Number(
    hover
      ?.querySelector('[data-shadow]')
      ?.getAttribute('transform')
      ?.match(/[\d.]+/)?.[0] ?? 0,
  )

  return (now) => {
    const phase = loop(now, DeckLoop.Steps * DeckStepMillis)
    const step = DeckLoop.step(phase)
    const seated = DeckLoop.seated(phase)
    const loaded = step >= DeckLoop.LoadedStep
    const playing = step >= DeckLoop.PlayingStep
    const insertion = DeckLoop.insertion(phase)
    set(lid, 'transform', `scale(1 ${Math.max(0.0001, DeckLoop.lid(phase)).toFixed(4)})`)
    set(seatedGroup, 'visibility', seated ? 'visible' : 'hidden')
    set(empty, 'visibility', seated ? 'hidden' : 'visible')
    set(tapeLight, 'fill', seated ? '#5ef2d6' : '#3d3d46')
    if (hover) {
      const lift = 1 - insertion
      hover.style.visibility = seated ? 'hidden' : 'visible'
      hover.style.transform = `translateY(${(-lift * 50).toFixed(2)}%) scale(${lerp(1, 1.12, lift).toFixed(4)})`
      views[1]?.shadow(hoverShadow * lift)
    }
    const turns = playing ? loop(now, DeckReelLoop) : 0
    for (const view of views) view.reels(0, turns, turns, 0)
    // Writes the intro's words: EJECT while the tape is still in, NO TAPE once
    // it is out, and so on.
    text(status, !loaded ? (seated ? 'EJECT' : 'NO TAPE') : !playing ? 'TAPE IN' : 'PLAY SP')
    text(readout, loaded ? `0:00:0${step - DeckLoop.LoadedStep}` : seated ? '-:--:--' : '12:00')
    readout?.classList.toggle('unset', !seated)
    if (play) {
      play.querySelector('[data-cap]')?.classList.toggle('down', playing)
      play.querySelector('[data-light]')?.classList.toggle('on', playing)
      set(play.querySelector('[data-glyph="play"]'), 'visibility', playing ? 'hidden' : 'visible')
      set(play.querySelector('[data-glyph="pause"]'), 'visibility', playing ? 'visible' : 'hidden')
    }
  }
}

function copyFrame(stage: HTMLElement): Frame | null {
  const room = stage.querySelector<HTMLElement>('[data-copy]')
  if (!room) return null
  const place = JSON.parse(room.dataset.copy ?? '{}') as {
    width: number
    height: number
    ends: number[][]
  }
  const tv = room.querySelector<HTMLElement>('[data-tv]')
  const sun = room.querySelector('[data-sun]')
  const back = room.querySelector('[data-back-hill]')
  const front = room.querySelector('[data-front-hill]')
  const noise = room.querySelector<SVGGElement>('[data-noise]')
  const counter = [...room.querySelectorAll('[data-osd="bottom-left"], [data-osd-shadow="bottom-left"]')]
  const copies = [...room.querySelectorAll('[data-copy-of]')]
  const tube = room.querySelector('svg.glass')?.getAttribute('viewBox')?.split(' ').map(Number) ?? []
  const [, , width = 257, height = 192.75] = tube

  return (now) => {
    tv?.style.setProperty('--bob', (-swing(loop(now, TelevisionBobLoop)) * Lift).toFixed(2))
    // HomeVideoScene: the sun rises and sinks over 5 s, the hills slide apart over 6 s.
    const slide = sway(loop(now, HillsLoop)) * 0.03
    set(sun, 'cy', ((0.3 - sway(loop(now, SunLoop)) * 0.06) * height).toFixed(2))
    set(back, 'cx', ((0.2 - slide) * width).toFixed(2))
    set(front, 'cx', ((0.85 + slide) * width).toFixed(2))
    if (noise) paintNoise(noise, NoiseBars.Tracking, width, height, now)
    const second = Math.min(59, Math.floor(loop(now, CounterLoop) * 60))
    for (const node of counter) text(node, `0:00:${String(second).padStart(2, '0')}`)
    const cycle = loop(now, FlightLoop)
    copies.forEach((copy, index) => {
      const flight = copyFlight(staggered(cycle, index / copies.length))
      const [ex = 0, ey = 0, et = 0] = place.ends[index] ?? []
      set(
        copy,
        'transform',
        `translate(${(place.width / 2 + ex * flight.reach * place.width).toFixed(2)} ${(place.height / 2 + ey * flight.reach * place.width).toFixed(2)}) rotate(${(et * flight.turn).toFixed(2)}) scale(${flight.scale.toFixed(4)})`,
      )
      set(copy, 'opacity', flight.alpha.toFixed(3))
    })
  }
}

export function startStage(stage: HTMLElement): void {
  const illustration =
    stage.dataset.stage === 'pick'
      ? pickFrame(stage)
      : stage.dataset.stage === 'pop'
        ? popFrame(stage)
        : copyFrame(stage)
  const frames = [stageFrame(stage), illustration].filter((frame): frame is Frame => frame !== null)
  whileOnScreen(stage, (now) => {
    for (const frame of frames) frame(now)
  })
}
