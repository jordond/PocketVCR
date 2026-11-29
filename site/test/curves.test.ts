// Pins the page's ports of the app's curves to the app's own tests (IntroKeyframesTest.kt,
// TapeReelsTest.kt, NoiseBarsTest.kt and ReelMotionTest.kt in mobile/core/test/com/pocketvcr/) and
// to values computed from the Kotlin functions on the JVM. A change on either side shows up here.
import { describe, expect, test } from 'vite-plus/test'
import {
  copyFlight,
  DeckLoop,
  gulp,
  Motion,
  pop,
  staggered,
  sway,
  swing,
  TapeWind,
  thumbnailFlight,
  ThumbnailAtTape,
} from '../src/scripts/curves'
import { NoiseBars, noiseHash, noiseRects, noiseUnit, PictureLines, streakRows } from '../src/scripts/noise'
import { ReelMotion, TapeReels } from '../src/scripts/reels'

const near = (actual: number, expected: number, tolerance = 0.001): void => {
  expect(Math.abs(actual - expected), `expected ${expected}, was ${actual}`).toBeLessThan(tolerance)
}

describe('IntroKeyframes', () => {
  test('swing rises to one and returns', () => {
    near(swing(0), 0)
    near(swing(0.5), 1)
    near(swing(1), 0)
  })

  test('sway goes both ways and returns', () => {
    near(sway(0.25), 1)
    near(sway(0.75), -1)
    near(sway(1), 0)
  })

  test('staggered wraps behind the start of the cycle', () => {
    near(staggered(0.1, 0.2), 0.9)
    near(staggered(0.5, 0.2), 0.3)
  })

  test('the easings end where they start and finish, and ease the way the app does', () => {
    for (const easing of [Motion.EaseOut, Motion.EaseIn]) {
      expect(easing(0)).toBe(0)
      expect(easing(1)).toBe(1)
    }
    // EaseOut is ahead of linear all the way, EaseIn behind it.
    expect(Motion.EaseOut(0.25)).toBeGreaterThan(0.5)
    expect(Motion.EaseIn(0.75)).toBeLessThan(0.5)
  })

  test('pop springs past one and settles', () => {
    expect(pop(0)).toBe(0)
    const samples = Array.from({ length: 60 }, (_, i) => pop(i / 60))
    expect(Math.max(...samples)).toBeGreaterThan(1)
    near(pop(2), 1)
  })

  test('thumbnailFlight starts far away and unseen, tops its arc over the tape, then stays gone', () => {
    const start = thumbnailFlight(0)
    expect([start.reach, start.turn, start.alpha]).toEqual([1, 1, 0])
    const over = thumbnailFlight(0.5)
    near(over.lift, 1)
    near(over.turn, 0)
    expect(over.alpha).toBe(1)
    for (const phase of [0.8, 0.9, 1]) {
      expect(thumbnailFlight(phase).reach).toBe(0)
      expect(thumbnailFlight(phase).alpha).toBe(0)
    }
  })

  test('copyFlight grows out of the middle and fades at the end', () => {
    const start = copyFlight(0)
    expect([start.reach, start.alpha]).toEqual([0, 0])
    expect(start.scale).toBeLessThan(1)
    expect(copyFlight(0.5).alpha).toBe(1)
    const end = copyFlight(1)
    near(end.reach, 1)
    near(end.scale, 1)
    expect(end.alpha).toBe(0)
  })

  test('gulp rests, goes wide and short, and comes back', () => {
    expect(gulp(0)).toEqual({ x: 1, y: 1 })
    expect(gulp(0.7)).toEqual({ x: 1, y: 1 })
    expect(gulp(0.78).x).toBeGreaterThan(1)
    expect(gulp(0.78).y).toBeLessThan(1)
    near(gulp(1).x, 1)
    near(gulp(1).y, 1)
  })

  /**
   * Returns the loop's phase `beats` after the first video reached the tape.
   */
  const beat = (beats: number): number => (((ThumbnailAtTape + beats / TapeWind.Videos) % 1) + 1) % 1

  test('TapeWind winds a share on for each video, then to the end and back', () => {
    for (let video = 0; video < TapeWind.Videos - 1; video++) {
      near(TapeWind.played(beat(video)), video / TapeWind.Videos)
      near(TapeWind.played(beat(video + 0.99)), (video + 1) / TapeWind.Videos)
    }
    near(TapeWind.played(beat(TapeWind.Videos - 1 + 0.58)), 1)
    near(TapeWind.played(beat(TapeWind.Videos - 1 + 0.99)), 0)
    near(TapeWind.played(0.999), TapeWind.played(0))
  })

  test('TapeWind writes the name as the first video winds on and wipes it once rewound', () => {
    expect(TapeWind.nameWritten(beat(0))).toBe(0)
    expect(TapeWind.nameWritten(beat(1.5))).toBe(1)
    expect(TapeWind.nameWritten(beat(TapeWind.Videos - 0.05))).toBe(0)
  })

  test('TapeWind gulps as each video lands', () => {
    for (let video = 0; video < TapeWind.Videos; video++) {
      expect(gulp(TapeWind.gulpPhase(beat(video - 0.05)))).toEqual({ x: 1, y: 1 })
      expect(gulp(TapeWind.gulpPhase(beat(video + 0.1))).x).toBeGreaterThan(1)
    }
  })

  test('DeckLoop counts a second at a time and rests while playing', () => {
    expect(DeckLoop.step(0)).toBe(0)
    expect(DeckLoop.step(0.13)).toBe(DeckLoop.LoadedStep)
    expect(DeckLoop.step(DeckLoop.RestPhase)).toBe(DeckLoop.PlayingStep)
    expect(DeckLoop.step(1)).toBe(DeckLoop.Steps - 1)
  })

  test('DeckLoop lifts the tape out, hangs it over the well and seats it again', () => {
    near(DeckLoop.insertion(0), 1)
    expect(DeckLoop.insertion(0.6 / DeckLoop.Steps)).toBe(0)
    expect(DeckLoop.insertion(1 / DeckLoop.Steps)).toBe(1)
    expect(DeckLoop.insertion(DeckLoop.RestPhase)).toBe(1)
    expect(DeckLoop.seated(0)).toBe(true)
    expect(DeckLoop.seated(0.5 / DeckLoop.Steps)).toBe(false)
    expect(DeckLoop.seated(DeckLoop.RestPhase)).toBe(true)
  })

  test('DeckLoop opens the lid as a cycle starts and shuts it while the tape plays', () => {
    expect(DeckLoop.lid(0)).toBe(1)
    expect(DeckLoop.lid(0.999)).toBe(1)
    expect(DeckLoop.lid(0.5 / DeckLoop.Steps)).toBe(0)
    expect(DeckLoop.lid(DeckLoop.RestPhase)).toBe(1)
  })
})

describe('TapeReels', () => {
  const tolerance = 0.01

  test('the packs run from the hub to full and meet at about three quarters', () => {
    near(TapeReels.takeUpRadiusMm(0), TapeReels.HubRadiusMm, tolerance)
    near(TapeReels.supplyRadiusMm(0), TapeReels.FullRadiusMm, tolerance)
    near(TapeReels.takeUpRadiusMm(1), TapeReels.FullRadiusMm, tolerance)
    near(TapeReels.takeUpRadiusMm(0.5), TapeReels.supplyRadiusMm(0.5), tolerance)
    near(TapeReels.takeUpRadiusMm(0.5) / TapeReels.FullRadiusMm, 0.74, tolerance)
    near(TapeReels.takeUpRadiusMm(-1), TapeReels.HubRadiusMm, tolerance)
    near(TapeReels.takeUpRadiusMm(2), TapeReels.FullRadiusMm, tolerance)
  })

  test('at the start of a two hour tape the hubs turn every 2.45 and 8.1 seconds', () => {
    const runtime = 120 * 60
    near(TapeReels.takeUpTurns(1 / runtime, runtime), 1 / 2.45, tolerance)
    near(TapeReels.supplyTurns(1 / runtime, runtime), 1 / 8.1, tolerance)
  })

  test('both reels turn as often over the whole tape', () => {
    near(TapeReels.takeUpTurns(1, 180), TapeReels.supplyTurns(1, 180), tolerance)
  })
})

describe('ReelMotion', () => {
  /**
   * Drives a ReelMotion as the player does: a frame every 16 ms, the position moving every third.
   */
  const rig = (start = 0.3, runtime = 180) => {
    const motion = new ReelMotion()
    let now = 0
    let played = start
    motion.advance(now, played, runtime, true)
    return {
      motion,
      get played() {
        return played
      },
      run(millis: number, perSecond: number) {
        const end = now + millis
        let sinceTick = 0
        while (now < end) {
          now += 16
          sinceTick += 16
          if (sinceTick >= 48) {
            played = Math.min(1, Math.max(0, played + (perSecond * sinceTick) / 1000))
            sinceTick = 0
          }
          motion.advance(now, played, runtime, true)
        }
      },
    }
  }

  // The site's ident: the hubs turn at the head of the tape while it holds at 0.
  test('spun at the head of the tape, the hubs turn at play speed and brake when stopped', () => {
    const runtime = 14
    const rate = TapeReels.takeUpTurns(1 / runtime, runtime)
    const spun = new ReelMotion()
    let now = 0
    for (; now < 2000; now += 16) spun.spin(now, rate, rate, 0, runtime)
    const before = spun.takeUpTurns
    spun.spin(now, rate, rate, 0, runtime)
    const step = spun.takeUpTurns - before
    near(step, rate * 0.016, rate * 0.002)
    // Braking takes several frames, not one.
    spun.spin((now += 16), 0, 0, 0, runtime)
    const braking = spun.takeUpTurns
    spun.spin((now += 16), 0, 0, 0, runtime)
    expect(spun.takeUpTurns - braking).toBeGreaterThan(0)
    for (let i = 0; i < 60; i++) spun.spin((now += 16), 0, 0, 0, runtime)
    expect(spun.resting).toBe(true)
  })

  test('in play the hubs turn slowly and do not blur', () => {
    const r = rig()
    r.run(3000, 1 / 180)
    expect(r.motion.takeUpTurns).toBeGreaterThan(0)
    expect(r.motion.blur).toBe(0)
    expect(r.motion.resting).toBe(false)
  })

  test('winding spins up over a few hundred milliseconds, then brakes and rests', () => {
    const r = rig()
    r.run(100, 1 / 6)
    expect(r.motion.blur).toBeLessThan(1)
    r.run(1200, 1 / 6)
    expect(r.motion.blur).toBe(1)
    const before = r.motion.takeUpTurns
    r.run(1000, 0)
    expect(r.motion.takeUpTurns).toBeGreaterThan(before)
    expect(r.motion.blur).toBe(0)
    expect(r.motion.resting).toBe(true)
  })

  test('rewinding turns both hubs backwards, and the end of the tape stops them dead', () => {
    const back = rig()
    const start = back.motion.takeUpTurns
    back.run(1000, -1 / 6)
    expect(back.motion.takeUpTurns).toBeLessThan(start)

    const end = rig(0.9)
    end.run(1500, 1 / 6)
    expect(end.played).toBe(1)
    expect(end.motion.resting).toBe(true)
  })
})

describe('NoiseBars', () => {
  test('noiseHash matches the Kotlin function on the JVM', () => {
    expect(noiseHash(0, 0, 0)).toBe(0)
    expect(noiseHash(1, 2, 3)).toBe(1258961253)
    expect(noiseHash(0, 17, 7)).toBe(882705529)
    expect(noiseHash(3, 29, -4)).toBe(-1116290335)
    near(noiseUnit(1, 2, 3), 0.22420081, 1e-6)
    near(noiseUnit(5, 11, -2), 0.5449455, 1e-6)
  })

  test('pause jitter matches the JVM for the first fields and spans three lines', () => {
    const first = Array.from({ length: 8 }, (_, field) => NoiseBars.jitter(NoiseBars.Pause, 0, field))
    expect(first).toEqual([-1, 2, 2, 0, -1, -1, -3, 3])
    const all = new Set(Array.from({ length: 120 }, (_, field) => NoiseBars.jitter(NoiseBars.Pause, 0, field)))
    expect([...all].toSorted((a, b) => a - b)).toEqual([-3, -2, -1, 0, 1, 2, 3])
  })

  test('search has half the speed less one bars forwards and plus one in reverse', () => {
    expect([3, 5, 7].map(NoiseBars.searchBarCount)).toEqual([1, 2, 3])
    expect([-3, -5, -7].map(NoiseBars.searchBarCount)).toEqual([2, 3, 4])
    expect(NoiseBars.search(1)).toBeNull()
    expect(NoiseBars.search(7)?.drift).toBeGreaterThan(0)
    expect(NoiseBars.search(-7)?.drift).toBe(-(NoiseBars.search(7)?.drift ?? 0))
  })

  test('bars are evenly spaced and wrap into the picture', () => {
    const reverse = NoiseBars.search(-7)
    if (!reverse) throw new Error('no bars')
    near(NoiseBars.center(reverse, 0, 0), 0.125)
    near(NoiseBars.center(reverse, 1, 0) - NoiseBars.center(reverse, 0, 0), 0.25)
    const forward = NoiseBars.search(3)
    if (!forward) throw new Error('no bars')
    near(NoiseBars.center(forward, 0, 0.7), 0.2)
    near(NoiseBars.center(forward, 0, -0.6), 0.9)
  })

  test('a pause bar shivers by three lines at most around its place', () => {
    const still = NoiseBars.center(NoiseBars.Pause, 0, 0) - NoiseBars.Pause.thickness / 2
    for (let field = 0; field < 120; field++) {
      const moved = Math.abs(NoiseBars.top(NoiseBars.Pause, 0, 0, field) - still)
      expect(moved).toBeLessThan(3 / PictureLines + 0.0001)
    }
  })

  test('streak rows round up, and a picture with no height has none', () => {
    expect(streakRows(10, 4)).toBe(3)
    expect(streakRows(10, 0)).toBe(0)
    expect(streakRows(Number.NaN, 4)).toBe(0)
  })

  test('the rects of a pause bar lie across the picture, a ground and its streaks', () => {
    const rects = noiseRects(NoiseBars.Pause, 548, 411, 0)
    expect(rects[0]).toMatchObject({ x: 0, width: 548, alpha: null })
    near(rects[0]?.height ?? 0, 41.1)
    expect(rects.length).toBeGreaterThan(10)
    for (const rect of rects.slice(1)) {
      expect(rect.alpha).toBeGreaterThanOrEqual(0.35)
      expect(rect.alpha).toBeLessThanOrEqual(1)
    }
  })
})
