// The rewind logo's curves, pinned to the same values as the app's RewindLogoCurvesTest.kt
// (mobile/core/test/com/pocketvcr/feature/intro/ui/components/). A change on either side shows up here.
import { describe, expect, test } from 'vite-plus/test'
import {
  bandProgress,
  Bands,
  EchoStep,
  echoAlpha,
  echoOffset,
  Echoes,
  frontAlpha,
  frontOffset,
  glyphOn,
  HandOffMillis,
  shine,
  smearSamples,
  SplashMillis,
  topAlpha,
} from '../src/scripts/rewind-logo'

const near = (actual: number, expected: number, tolerance = 0.0001): void => {
  expect(Math.abs(actual - expected), `expected ${expected}, was ${actual}`).toBeLessThan(tolerance)
}

describe('RewindLogoCurves', () => {
  test('the pinned positions at 0, 440, 1000 and 1380 ms', () => {
    near(frontOffset(0), 0.38)
    near(frontOffset(440), 0)
    near(echoOffset(0, 440), 0.60605)
    near(echoOffset(1, 440), 1.0702)
    near(echoOffset(0, 1000), 0.11488)
    near(echoOffset(4, 1000), 0.60814)
    near(echoOffset(4, 1380), 0.57432)
    near(bandProgress(0, 2400), 0.75546)
  })

  test('the front is at rest from 440', () => {
    near(frontOffset(440), 0)
    near(frontOffset(2000), 0)
    near(frontAlpha(260), 1)
    near(shine(560), 1)
  })

  test('each echo starts a little lower than the one in front of it', () => {
    for (let i = 0; i < Echoes; i++) {
      near(echoOffset(i, 0), 1 + 0.1 * i)
      near(echoAlpha(i, 360 + 75 * i), 0)
      near(echoAlpha(i, 500 + 75 * i), 1)
    }
  })

  test('each echo has reached its step 720 ms after it started, the last by 1380', () => {
    for (let i = 0; i < Echoes; i++) near(echoOffset(i, 1080 + 75 * i), EchoStep * (i + 1))
    near(echoOffset(Echoes - 1, 1380), EchoStep * Echoes)
  })

  test('the top line fades in and the glyph flickers on', () => {
    near(topAlpha(0), 0)
    near(topAlpha(180), 1)
    expect(glyphOn(439)).toBe(false)
    expect(glyphOn(450)).toBe(true)
    expect(glyphOn(490)).toBe(false)
    expect(glyphOn(720)).toBe(true)
  })

  test('the smear draws one copy at rest and at most six', () => {
    expect(smearSamples(0)).toBe(1)
    expect(smearSamples(3)).toBe(3)
    expect(smearSamples(100)).toBe(6)
  })

  test('each band rises over its 330 ms and the last ends at the hand-off', () => {
    for (let i = 0; i < Bands; i++) {
      near(bandProgress(i, SplashMillis + 55 * i), 0)
      near(bandProgress(i, SplashMillis + 55 * i + 330), 1)
    }
    expect(HandOffMillis).toBe(2805)
    near(bandProgress(Bands - 1, HandOffMillis - 1), 1, 0.001)
    near(bandProgress(Bands - 1, HandOffMillis), 1)
  })
})
