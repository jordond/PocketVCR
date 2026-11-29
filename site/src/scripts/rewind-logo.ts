// Draws the rewind logo, which the app plays as a splash before intro card 1. The curves are a
// line-for-line port of the app's RewindLogoCurves.kt (mobile/core/src/com/pocketvcr/ui/
// components/brand/), with the Kotlin names, and test/rewind-logo.test.ts pins the same values as
// RewindLogoCurvesTest.kt. The drawing is the landing prototype's `logo()` and `starfield()`, sized
// for the television: the big word fills 78% of the tube and the whole logo is centred.

import { inOutCubic, outQuint, span } from './curves'

/**
 * Height of a capital, in sizes of the big word.
 */
export const CapHeight = 0.74
/**
 * Distance below the big word where each echo rests, one step per layer, in sizes of the big word.
 */
export const RestStep = 0.085
/**
 * `RestStep` in capital heights, the unit `echoOffset` works in.
 */
export const EchoStep = RestStep / CapHeight
/**
 * Size of the top line, and the height of its baseline above the top of the big word, in
 * sizes of the big word.
 */
export const TopSize = 0.3
export const TopRaise = 0.135
/**
 * Height of the rewind glyph in sizes of the top line, its width per triangle in its heights,
 * and its centre's lift.
 */
export const GlyphHeight = 0.62
export const GlyphWidth = 0.55
export const GlyphLift = 0.36
/**
 * Reach of the motion blur behind each moving layer, and the maximum copies it draws.
 */
export const SmearMillis = 40
export const SmearCopies = 6
export const SmearSpacing = 1.5
export const SmearAlpha = 0.35
export const Echoes = 5
/**
 * Time the app's hand-off begins. The television cuts to the footage later, at
 * `IdentEnd` in ident.ts.
 */
export const SplashMillis = 2200
export const Bands = Echoes + 1
export const BandLag = 55
export const BandMillis = 330
export const HandOffMillis = SplashMillis + BandMillis + (Bands - 1) * BandLag

const TopFadeMillis = 180
const FrontRiseStart = 100
const FrontRiseEnd = 440
const FrontFrom = 0.38
const FrontFadeEnd = 260
const ShineStart = 300
const ShineEnd = 560
const EchoStart = 360
const EchoLag = 75
const EchoFadeMillis = 140
const EchoRiseMillis = 720
const EchoFrom = 1
const EchoFromStep = 0.1
const GlyphStart = 440
const GlyphSteady = 720
const GlyphFlicker = 60

export const topAlpha = (t: number): number => span(t, 0, TopFadeMillis)

export const glyphOn = (t: number): boolean =>
  t >= GlyphSteady || (t >= GlyphStart && Math.floor(t / GlyphFlicker) % 2 === 1)

/**
 * Returns how far below its place the front of the big word is, in capital heights.
 */
export const frontOffset = (t: number): number => FrontFrom * (1 - outQuint(span(t, FrontRiseStart, FrontRiseEnd)))

export const frontAlpha = (t: number): number => span(t, FrontRiseStart, FrontFadeEnd)

export const shine = (t: number): number => span(t, ShineStart, ShineEnd)

const echoStart = (index: number): number => EchoStart + index * EchoLag

export const echoAlpha = (index: number, t: number): number =>
  span(t, echoStart(index), echoStart(index) + EchoFadeMillis)

/**
 * Returns how far below the big word echo `index` is, in capital heights.
 */
export function echoOffset(index: number, t: number, step = EchoStep): number {
  const from = EchoFrom + EchoFromStep * index
  const to = step * (index + 1)
  return from + (to - from) * outQuint(span(t, echoStart(index), echoStart(index) + EchoRiseMillis))
}

export const smearSamples = (distance: number): number => Math.min(SmearCopies, 1 + Math.floor(distance / SmearSpacing))

export function bandProgress(index: number, t: number): number {
  const start = SplashMillis + index * BandLag
  return inOutCubic(span(t, start, start + BandMillis))
}

/**
 * Mirrors the app's Palette: the ground, the stars, the echoes front to back, and the
 * logo's own two colours.
 */
const Ink = { deep: '#0C0C22', paper: '#F6EFDC', yellow: '#FFD400', goldShade: '#C9A400', yellowLight: '#FFE45C' }
const EchoColours = ['#FF7A1A', '#FF5FA8', '#D6006F', '#007F86', '#2EC4C9']
const TopFrom = '#2EC4C9'
const TopTo = '#FF5FA8'

/**
 * Share of the tube's width the big word takes, and the maximum share of its height.
 */
const WidthShare = 0.78
const HeightCap = 0.3
const ProbeSize = 100
const TopLeading = 1.15
const TopStroke = 0.07
const Outline = 0.045

const Stars = Array.from({ length: 90 }, () => ({
  x: Math.random(),
  y: Math.random(),
  r: Math.random() * 1.3 + 0.3,
  v: Math.random() * 0.012 + 0.004,
  a: Math.random() * 0.6 + 0.3,
}))

/**
 * Draws the ink ground behind the logo: a soft glow, paper stars drifting down and
 * short noise streaks.
 */
export function drawStarfield(ctx: CanvasRenderingContext2D, w: number, h: number, now: number): void {
  ctx.fillStyle = Ink.deep
  ctx.fillRect(0, 0, w, h)
  const glow = ctx.createRadialGradient(w / 2, h * 0.45, 10, w / 2, h * 0.45, Math.max(w, h) * 0.6)
  glow.addColorStop(0, 'rgba(52,52,106,.55)')
  glow.addColorStop(1, 'rgba(12,12,34,0)')
  ctx.fillStyle = glow
  ctx.fillRect(0, 0, w, h)
  ctx.fillStyle = Ink.paper
  for (const star of Stars) {
    ctx.globalAlpha = star.a
    ctx.fillRect(star.x * w, ((star.y + (now / 1000) * star.v) % 1) * h, star.r, star.r)
  }
  for (let i = 0; i < 18; i++) {
    ctx.globalAlpha = Math.random() * 0.14
    ctx.fillRect(Math.random() * w, Math.random() * h, Math.random() * 50 + 8, 1)
  }
  ctx.globalAlpha = 1
}

/**
 * Draws the logo `t` milliseconds in, on a canvas `w` by `h` in CSS pixels at `dpr`, in `family`:
 * the top line, the big word's echoes trailing up into a stack, and its front, each motion blurred.
 */
export function drawRewindLogo(
  ctx: CanvasRenderingContext2D,
  w: number,
  h: number,
  t: number,
  dpr: number,
  family: string,
): void {
  const text = 'POCKETVCR'
  const [left, right] = ['BE KIND', 'REWIND']
  ctx.font = `${ProbeSize}px ${family}`
  const big = Math.min((ProbeSize * (w * WidthShare)) / ctx.measureText(text).width, h * HeightCap)
  ctx.font = `${big}px ${family}`
  const bw = ctx.measureText(text).width
  const capH = big * CapHeight
  const rest = big * RestStep
  const topSize = big * TopSize
  const blockH = topSize * TopLeading + capH + rest * Echoes
  const bx = (w - bw) / 2
  const by = (h - blockH) / 2 + topSize * TopLeading + capH
  ctx.lineJoin = 'round'
  ctx.textBaseline = 'alphabetic'

  // Draws the top line, outline only, and the glyph between its words.
  ctx.font = `${topSize}px ${family}`
  const lw = ctx.measureText(left).width
  const rw = ctx.measureText(right).width
  const gh = topSize * GlyphHeight
  const topY = by - capH - big * TopRaise
  const gradient = ctx.createLinearGradient(bx, 0, bx + bw, 0)
  gradient.addColorStop(0, TopFrom)
  gradient.addColorStop(1, TopTo)
  ctx.globalAlpha = topAlpha(t)
  ctx.strokeStyle = gradient
  ctx.lineWidth = Math.max(1.2, topSize * TopStroke)
  ctx.strokeText(left, bx, topY)
  ctx.strokeText(right, bx + bw - rw, topY)
  if (glyphOn(t)) {
    const gw = gh * GlyphWidth
    const cx = bx + lw + (bw - lw - rw) / 2
    const cy = topY - topSize * GlyphLift
    ctx.beginPath()
    for (const off of [-gw / 2, gw / 2]) {
      ctx.moveTo(cx + off + gw / 2, cy - gh / 2)
      ctx.lineTo(cx + off - gw / 2, cy)
      ctx.lineTo(cx + off + gw / 2, cy + gh / 2)
      ctx.closePath()
    }
    ctx.stroke()
  }
  ctx.globalAlpha = 1
  if (frontAlpha(t) <= 0) return

  ctx.font = `${big}px ${family}`
  const stroke = big * Outline
  const stamp = (fill: string | CanvasGradient, offset: number, alpha: number) => {
    ctx.globalAlpha = alpha
    ctx.setTransform(dpr, 0, 0, dpr, bx * dpr, (by + offset) * dpr)
    ctx.strokeStyle = Ink.deep
    ctx.lineWidth = stroke
    ctx.strokeText(text, 0, 0)
    ctx.fillStyle = fill
    ctx.fillText(text, 0, 0)
  }
  // Draws the motion blur: stamps the layer along the path it covered in the last `SmearMillis`.
  const smeared = (fill: string, at: (t: number) => number, alpha: number) => {
    const now = at(t)
    const then = at(t - SmearMillis)
    const copies = smearSamples(Math.abs(then - now))
    for (let k = copies - 1; k >= 0; k--)
      stamp(fill, now + (then - now) * (k / copies), alpha * (k === 0 ? 1 : SmearAlpha))
  }
  for (let i = Echoes - 1; i >= 0; i--) {
    const alpha = echoAlpha(i, t)
    if (alpha > 0) smeared(EchoColours[i] ?? Ink.paper, (at) => capH * echoOffset(i, at), alpha)
  }
  smeared(Ink.goldShade, (at) => capH * frontOffset(at), frontAlpha(t))
  const gloss = shine(t)
  if (gloss > 0) {
    const face = ctx.createLinearGradient(0, -capH, 0, 0)
    face.addColorStop(0, Ink.yellowLight)
    face.addColorStop(0.55, Ink.yellow)
    face.addColorStop(1, Ink.goldShade)
    stamp(face, capH * frontOffset(t), gloss)
  }
  ctx.globalAlpha = 1
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0)
}
