// Ports the app's intro keyframes line for line (mobile/core/src/com/pocketvcr/feature/intro/ui/
// components/IntroKeyframes.kt), with the easings they use (designsystem/theme/Motion.kt). The
// names match the Kotlin ones, so a change on either side can be found on the other.
// test/curves.test.ts pins them.

const FullTurn = 2 * Math.PI

/**
 * Ports Kotlin's `Float.mod(1f)`: returns 0 up to 1, even for a negative phase.
 */
export const mod1 = (value: number): number => ((value % 1) + 1) % 1

export const lerp = (from: number, to: number, along: number): number => from + (to - from) * along

export const clamp = (value: number, min = 0, max = 1): number => Math.min(max, Math.max(min, value))

/**
 * Ports Compose's `CubicBezierEasing`: the curve through (0, 0), the two control points
 * and (1, 1), read at x.
 */
export function cubicBezier(x1: number, y1: number, x2: number, y2: number): (fraction: number) => number {
  const at = (a: number, b: number, t: number): number =>
    3 * (1 - t) * (1 - t) * t * a + 3 * (1 - t) * t * t * b + t * t * t
  return (fraction) => {
    if (fraction <= 0) return 0
    if (fraction >= 1) return 1
    // Bisects: x rises with t on every easing the app uses, and 30 halvings are finer than a float.
    let low = 0
    let high = 1
    let t = fraction
    for (let i = 0; i < 30; i++) {
      t = (low + high) / 2
      if (at(x1, x2, t) < fraction) low = t
      else high = t
    }
    return at(y1, y2, t)
  }
}

/**
 * Mirrors the app's `Motion` durations and easings from `Motion.kt`.
 */
export const Motion = {
  Fast: 90,
  Slow: 400,
  BlinkLoop: 1000,
  EaseOut: cubicBezier(0.2, 0.7, 0.2, 1),
  EaseIn: cubicBezier(0.6, 0, 0.9, 0.4),
  /**
   * Starting scale for a mark or sticker that springs up with `pop`.
   */
  PopFrom: 0.5,
} as const

/**
 * Easing used only by the intro.
 */
const InOut = cubicBezier(0.4, 0, 0.6, 1)

/**
 * Ports `Motion.Pop` (`spring(dampingRatio = 0.55f, stiffness = 400f)`). Returns the spring's
 * value `seconds` after it began, going from 0 to 1 and starting at rest. It overshoots and
 * settles, as the app's does.
 */
export function pop(seconds: number): number {
  if (seconds <= 0) return 0
  const damping = 0.55
  const natural = Math.sqrt(400)
  const damped = natural * Math.sqrt(1 - damping * damping)
  const decay = Math.exp(-damping * natural * seconds)
  return 1 - decay * (Math.cos(damped * seconds) + ((damping * natural) / damped) * Math.sin(damped * seconds))
}

/**
 * Rises from 0 to 1 and falls back to 0 over one cycle.
 */
export const swing = (phase: number): number => (1 - Math.cos(phase * FullTurn)) / 2

/**
 * Goes from 0 to 1, back through 0 to -1 and home over one cycle.
 */
export const sway = (phase: number): number => Math.sin(phase * FullTurn)

/**
 * Returns the phase of something that runs `share` of a cycle behind `phase`.
 */
export const staggered = (phase: number, share: number): number => mod1(phase - share)

export const span = (phase: number, from: number, to: number): number => clamp((phase - from) / (to - from))

/**
 * Ports the rewind logo's easings (RewindLogoCurves.kt). No cubic bezier in Motion matches them.
 */
export const outQuint = (x: number): number => 1 - Math.pow(1 - x, 5)

export const inOutCubic = (x: number): number => (x < 0.5 ? 4 * x * x * x : 1 - Math.pow(-2 * x + 2, 3) / 2)

/**
 * Describes where something in flight is. `reach` is how much of its far offset it has, `lift` how
 * much of its arc it has risen, and `turn` how much of its tilt it has.
 */
export interface Flight {
  reach: number
  lift: number
  turn: number
  scale: number
  alpha: number
}

const ThumbnailShown = 0.08
const ThumbnailOverTape = 0.5
/**
 * Point in its `thumbnailFlight` where a video reaches the tape.
 */
export const ThumbnailAtTape = 0.74
const ThumbnailGone = 0.8
const ThumbnailReachOverTape = 0.4
const ThumbnailScaleOverTape = 0.85
const ThumbnailScaleAtTape = 0.25
const ThumbnailScaleGone = 0.1

/**
 * Flies a video into the tape: it arcs in over the cassette, shrinks into it and is gone for
 * the rest of the cycle.
 */
export function thumbnailFlight(phase: number): Flight {
  if (phase <= ThumbnailOverTape) {
    const along = InOut(span(phase, 0, ThumbnailOverTape))
    return {
      reach: lerp(1, ThumbnailReachOverTape, along),
      lift: along,
      turn: 1 - along,
      scale: lerp(1, ThumbnailScaleOverTape, along),
      alpha: span(phase, 0, ThumbnailShown),
    }
  }
  if (phase <= ThumbnailAtTape) {
    const along = InOut(span(phase, ThumbnailOverTape, ThumbnailAtTape))
    return {
      reach: lerp(ThumbnailReachOverTape, 0, along),
      lift: 1 - along,
      turn: 0,
      scale: lerp(ThumbnailScaleOverTape, ThumbnailScaleAtTape, along),
      alpha: 1,
    }
  }
  const along = span(phase, ThumbnailAtTape, ThumbnailGone)
  return { reach: 0, lift: 0, turn: 0, scale: lerp(ThumbnailScaleAtTape, ThumbnailScaleGone, along), alpha: 1 - along }
}

const CopyShown = 0.12
const CopyFading = 0.85
const CopyStartScale = 0.2

/**
 * Flies a copy out of the television: it grows as it leaves and fades at the end of its travel.
 */
export function copyFlight(phase: number): Flight {
  const along = Motion.EaseOut(clamp(phase))
  return {
    reach: along,
    lift: 0,
    turn: along,
    scale: lerp(CopyStartScale, 1, along),
    alpha: Math.min(span(phase, 0, CopyShown), 1 - span(phase, CopyFading, 1)),
  }
}

export interface Squash {
  x: number
  y: number
}

const None: Squash = { x: 1, y: 1 }
const GulpStart = 0.7
const GulpWide = 0.78
const GulpTall = 0.86
const Wide: Squash = { x: 1.06, y: 0.95 }
const Tall: Squash = { x: 0.98, y: 1.03 }

const between = (from: Squash, to: Squash, along: number): Squash => ({
  x: lerp(from.x, to.x, along),
  y: lerp(from.y, to.y, along),
})

/**
 * Squashes the cassette as it swallows a video: at rest for most of the cycle, then wide,
 * then tall, then back.
 */
export function gulp(phase: number): Squash {
  if (phase <= GulpStart) return None
  if (phase <= GulpWide) return between(None, Wide, span(phase, GulpStart, GulpWide))
  if (phase <= GulpTall) return between(Wide, Tall, span(phase, GulpWide, GulpTall))
  return between(Tall, None, span(phase, GulpTall, 1))
}

/**
 * Drives the tape on the first card as it records the videos that fly into it, on a loop of
 * `TapeWind.Videos` beats, one per video. As each video reaches the tape the reels wind a share of
 * the tape on, and the name is written while the first one winds on. After the last one the tape
 * rewinds and its label is wiped.
 */
export const TapeWind = (() => {
  const Videos = 4
  const WindEnd = 0.55
  const RewindStart = 0.6
  const RewindEnd = 0.85
  const NameStarted = 0.05
  /**
   * Lead that puts the squash of `gulp` where a video reaches the tape.
   */
  const GulpLead = 0.69

  /**
   * Returns beats since the first video reached the tape at the loop's phase,
   * from 0 up to `Videos`.
   */
  const sinceLanding = (phase: number): number => mod1(phase - ThumbnailAtTape) * Videos

  return {
    Videos,
    /**
     * Share of a still tape that has passed onto the right reel.
     */
    RestPlayed: 0.5,
    sinceLanding,
    /**
     * Returns the share of the tape that has passed onto the right reel at the loop's phase.
     */
    played(phase: number): number {
      const beats = sinceLanding(phase)
      const video = Math.floor(beats)
      const wound = (video + InOut(span(beats - video, 0, WindEnd))) / Videos
      const rewound = video < Videos - 1 ? 0 : InOut(span(beats - video, RewindStart, RewindEnd))
      return lerp(wound, 0, rewound)
    },
    /**
     * Returns how much of the name is on the label. It is written as the first video winds on, and
     * wiped once the tape has rewound.
     */
    nameWritten(phase: number): number {
      const beats = sinceLanding(phase)
      return beats >= Videos - 1 + RewindEnd ? 0 : span(beats, NameStarted, WindEnd)
    },
    /**
     * Returns the phase of the tape's `gulp`, which starts each time a video reaches it.
     */
    gulpPhase: (phase: number): number => mod1(sinceLanding(phase) + GulpLead),
  }
})()

/**
 * Drives the deck's loop on the second card, one second per step: empty, loaded, then playing.
 */
export const DeckLoop = (() => {
  const Steps = 8
  const LoadedStep = 1
  const PlayingStep = 2
  const LidOpen = 0.2
  const Lifted = 0.5
  const Dropping = 0.65
  const LidShut = 0.3

  return {
    Steps,
    LoadedStep,
    PlayingStep,
    /**
     * Middle of the first playing step. A still deck shows this.
     */
    RestPhase: (PlayingStep + 0.5) / Steps,
    step: (phase: number): number => clamp(Math.trunc(phase * Steps), 0, Steps - 1),
    /**
     * Returns whether the cassette lies in the well: while it is loaded, and at the start of a
     * cycle until the lid has opened.
     */
    seated(phase: number): boolean {
      const beat = phase * Steps
      return beat >= LoadedStep || beat < LidOpen
    },
    /**
     * Returns how far the cassette is in the well, from 0 above it to 1 seated.
     */
    insertion(phase: number): number {
      const beat = phase * Steps
      if (beat >= LoadedStep || beat <= LidOpen) return 1
      if (beat <= Lifted) return 1 - Motion.EaseOut(span(beat, LidOpen, Lifted))
      if (beat <= Dropping) return 0
      return Motion.EaseIn(span(beat, Dropping, LoadedStep))
    },
    /**
     * Returns how far the lid is shut, from 0 to 1. It opens as a cycle starts and shuts over
     * the loaded cassette.
     */
    lid(phase: number): number {
      const beat = phase * Steps
      return beat < LoadedStep ? 1 - span(beat, 0, LidOpen) : span(beat, LoadedStep, LoadedStep + LidShut)
    },
  }
})()
