// Plays the head of the tape: the rewind logo on the hero television, then a short cut into the
// footage, which is already playing under it. The deck drives it from its own frame, so the ident
// holds with the deck while the set is off screen. Ported from the landing prototype's television.

import { noiseRects, PictureLines, type NoiseBars } from './noise'
import { drawRewindLogo, drawStarfield } from './rewind-logo'

/**
 * Durations: how long the logo plays before the cut, and how long the cut runs over the footage.
 */
export const IdentEnd = 2600
export const CutMillis = 220

/**
 * Length of the burst of noise the ident opens on, which fades out.
 */
const OpenMillis = 120
const OpenBar: NoiseBars = { count: 1, thickness: 0.4, jitterLines: 6, drift: 0, offset: 0 }
/**
 * Thickness of the cut's bar. The bar sweeps up the picture as the flash fades, from the foot to
 * the top, and always stays inside it.
 */
const CutThickness = 0.35
const CutJitterLines = 6
/**
 * Maximum distance the jitter moves the bar. The bar is kept that far in from each
 * edge so it never wraps.
 */
const CutJitter = CutJitterLines / PictureLines
const CutFrom = 1 - CutThickness / 2 - CutJitter
const CutTravel = 1 - CutThickness - 2 * CutJitter
const FlashAlpha = 0.5
const ScanlineAlpha = 0.1
const MaxDpr = 2

export type IdentState = 'ident' | 'cut' | 'done'

export interface Ident {
  /**
   * Resolves once the display face has loaded. Until then the deck holds the ident at 0 ms.
   */
  ready: Promise<void>
  /**
   * Draws the ident `ms` into it. `now` only drifts the stars.
   */
  draw(ms: number, now: number): IdentState
  clear(): void
}

export function identOf(canvas: HTMLCanvasElement): Ident | null {
  const ctx = canvas.getContext('2d')
  if (!ctx) return null
  // The Astro Font API names the family, so the canvas takes the same list the page does.
  const family = getComputedStyle(document.documentElement).getPropertyValue('--font-display').trim() || 'sans-serif'
  let w = 0
  let h = 0
  let dpr = 1
  const size = () => {
    const rect = canvas.getBoundingClientRect()
    dpr = Math.min(devicePixelRatio || 1, MaxDpr)
    w = rect.width
    h = rect.height
    canvas.width = Math.max(1, Math.round(w * dpr))
    canvas.height = Math.max(1, Math.round(h * dpr))
  }
  new ResizeObserver(size).observe(canvas)
  size()

  const noise = (bars: NoiseBars, alpha: number, now: number) => {
    for (const rect of noiseRects(bars, w, h, now)) {
      ctx.globalAlpha = alpha * (rect.alpha ?? 1)
      ctx.fillStyle = rect.alpha === null ? '#101010' : '#ededed'
      ctx.fillRect(rect.x, rect.y, rect.width, rect.height)
    }
    ctx.globalAlpha = 1
  }

  const clear = () => {
    ctx.setTransform(1, 0, 0, 1, 0, 0)
    ctx.clearRect(0, 0, canvas.width, canvas.height)
  }

  const draw = (ms: number, now: number): IdentState => {
    if (ms >= IdentEnd + CutMillis) {
      clear()
      return 'done'
    }
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0)
    if (ms < IdentEnd) {
      drawStarfield(ctx, w, h, now)
      drawRewindLogo(ctx, w, h, ms, dpr, family)
      if (ms > 0 && ms < OpenMillis) noise(OpenBar, 1 - ms / OpenMillis, now)
      ctx.globalAlpha = ScanlineAlpha
      ctx.fillStyle = '#000'
      for (let y = 0; y < h; y += 3) ctx.fillRect(0, y, w, 1)
      ctx.globalAlpha = 1
      return 'ident'
    }
    // Draws the cut over the footage: the canvas is clear except for the noise bar and the flash.
    ctx.clearRect(0, 0, w, h)
    const k = Math.min(1, (ms - IdentEnd) / CutMillis)
    const center = CutFrom - k * CutTravel
    noise({ count: 1, thickness: CutThickness, jitterLines: CutJitterLines, drift: 0, offset: center - 0.5 }, 1, now)
    ctx.globalAlpha = (1 - k) * FlashAlpha
    ctx.fillStyle = '#fff'
    ctx.fillRect(0, 0, w, h)
    ctx.globalAlpha = 1
    return 'cut'
  }

  const ready = document.fonts.load(`40px ${family}`).then(
    () => undefined,
    () => undefined,
  )
  return { ready, draw, clear }
}
