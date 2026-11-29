// Draws the noise bars a 2-head deck shows when its heads cross tracks they cannot read. Ported
// from the app's NoiseBars.kt (mobile/core/src/com/pocketvcr/ui/hardware/television/). Positions
// and sizes are shares of the picture height. The page draws them as SVG rects over the footage, as
// the app draws them over the video surface.

/**
 * Line count of one field of a VHS picture. Jitter is counted in these lines.
 */
export const PictureLines = 240
export const FieldsPerSecond = 30

/**
 * Bar thickness for a 2-head deck in SP: 8 to 12 percent of the picture height.
 */
const TwoHeadThickness = 0.1
const SearchDrift = 0.03
const SearchJitterLines = 2
const PauseBarOffset = 0.3
const PauseJitterLines = 3

const StreakLines = 2
const MinStreak = 0.01
const MaxStreak = 0.12
const MinStreakAlpha = 0.35

const HashA = 374761393
const HashB = 668265263
const HashC = 1274126177
const HashD = 1103515245
const UnitMask = 0xffff

/**
 * Hashes to the same value in every run, so the noise needs no state and tests can pin it.
 * `Math.imul` reproduces Kotlin's `Int` overflow.
 */
export function noiseHash(a: number, b: number, c: number): number {
  let hash = (Math.imul(a, HashA) + Math.imul(b, HashB) + Math.imul(c, HashD)) | 0
  hash = Math.imul(hash ^ (hash >>> 13), HashC)
  return hash ^ (hash >>> 16)
}

export const noiseUnit = (a: number, b: number, c: number): number => (noiseHash(a, b, c) & UnitMask) / UnitMask

/**
 * Ports Kotlin's `Int.mod`: never negative.
 */
const modInt = (value: number, by: number): number => ((value % by) + by) % by

export interface NoiseBars {
  count: number
  thickness: number
  /**
   * Maximum lines each bar is displaced by, chosen anew every field.
   */
  jitterLines: number
  /**
   * Speed the bars travel down the picture, in picture heights per second. Negative is up.
   */
  drift: number
  /**
   * Starting position of the evenly spaced bars, before they drift.
   */
  offset: number
}

const bars = (count: number, thickness: number, jitterLines: number, drift = 0, offset = 0): NoiseBars => ({
  count,
  thickness,
  jitterLines,
  drift,
  offset,
})

export const NoiseBars = {
  /**
   * Pause: one bar that holds its place and shivers.
   */
  Pause: bars(1, TwoHeadThickness, PauseJitterLines, 0, PauseBarOffset),

  /**
   * Returns the bars of picture search at a signed rate, or null at a rate that crosses no track.
   */
  search(rate: number): NoiseBars | null {
    const count = NoiseBars.searchBarCount(rate)
    return count === 0 ? null : bars(count, TwoHeadThickness, SearchJitterLines, SearchDrift * Math.sign(rate))
  },

  /**
   * Returns `(n - 1) / 2` bars forwards and `(n + 1) / 2` in reverse, which is why
   * search speeds are odd.
   */
  searchBarCount: (rate: number): number => {
    const speed = Math.abs(rate)
    return Math.max(0, Math.round(rate < 0 ? (speed + 1) / 2 : (speed - 1) / 2))
  },

  /**
   * Tracking bar on the intro's third card: one thin bar that rolls down the picture (`TrackingBar`
   * in IntroIllustrations.kt).
   */
  Tracking: bars(1, 0.06, 1, 0.3),

  /**
   * Returns the middle of bar `index` once the bars have `travelled`, wrapped into the picture.
   */
  center: (bars: NoiseBars, index: number, travelled: number): number =>
    ((((index + 0.5) / bars.count + bars.offset + travelled) % 1) + 1) % 1,

  jitter: (bars: NoiseBars, index: number, field: number): number =>
    modInt(noiseHash(index, field, 7), 2 * bars.jitterLines + 1) - bars.jitterLines,

  /**
   * Returns the top edge of bar `index` in `field`, with its jitter. It can lie above the picture.
   */
  top: (bars: NoiseBars, index: number, travelled: number, field: number): number =>
    NoiseBars.center(bars, index, travelled) - bars.thickness / 2 + NoiseBars.jitter(bars, index, field) / PictureLines,

  /**
   * Returns the time for one trip of the whole picture height, so the loop ends where it began.
   */
  driftCycleMillis: (bars: NoiseBars): number => (bars.drift === 0 ? 1000 : Math.round(1000 / Math.abs(bars.drift))),
}

/**
 * Describes one rectangle of a bar: the dark ground, or a pale streak with its alpha.
 */
export interface NoiseRect {
  x: number
  y: number
  width: number
  height: number
  /**
   * Null for the ground.
   */
  alpha: number | null
}

/**
 * Returns how many rows of streaks fill a bar `height` tall. None for a picture with no height.
 */
export const streakRows = (height: number, rowHeight: number): number =>
  rowHeight > 0 && height > 0 && Number.isFinite(height) ? Math.ceil(height / rowHeight) : 0

/**
 * Draws high-contrast horizontal streaks with no colour, different in every field (`drawNoiseBar`).
 */
function noiseBar(out: NoiseRect[], width: number, pictureHeight: number, top: number, height: number, seed: number) {
  out.push({ x: 0, y: top, width, height, alpha: null })
  const rowHeight = (pictureHeight / PictureLines) * StreakLines
  const rows = streakRows(height, rowHeight)
  for (let row = 0; row < rows; row++) {
    const y = top + row * rowHeight
    const streakHeight = Math.min(rowHeight, top + height - y)
    let x = -noiseUnit(seed, row, 0) * MaxStreak * width
    let streak = 0
    while (x < width) {
      streak++
      const length = (MinStreak + noiseUnit(seed, row, streak) * (MaxStreak - MinStreak)) * width
      if (streak % 2 === 0) {
        const alpha = MinStreakAlpha + noiseUnit(seed, row, -streak) * (1 - MinStreakAlpha)
        out.push({ x, y, width: length, height: streakHeight, alpha })
      }
      x += length
    }
  }
}

/**
 * Returns every rectangle of `bars` over a picture `width` by `height` at `millis` on the
 * clock. The field changes 30 times a second and the drift runs on its own loop, as
 * `NoiseBarOverlay` reads them.
 */
export function noiseRects(bars: NoiseBars, width: number, height: number, millis: number): NoiseRect[] {
  const field = Math.trunc(((millis % 1000) / 1000) * FieldsPerSecond)
  const cycle = NoiseBars.driftCycleMillis(bars)
  const travelled = bars.drift === 0 ? 0 : ((millis % cycle) / cycle) * Math.sign(bars.drift)
  const thickness = bars.thickness * height
  const out: NoiseRect[] = []
  for (let index = 0; index < bars.count; index++) {
    const top = NoiseBars.top(bars, index, travelled, field) * height
    const seed = noiseHash(index, field, 0)
    noiseBar(out, width, height, top, thickness, seed)
    if (top < 0) noiseBar(out, width, height, top + height, thickness, seed)
    else if (top + thickness > height) noiseBar(out, width, height, top - height, thickness, seed)
  }
  return out
}
