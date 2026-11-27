package com.pocketvcr.feature.intro.ui.components

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val Tolerance = 0.0001f

/** The site's test/rewind-logo.test.ts pins the same values, so the two logos cannot drift apart. */
class RewindLogoCurvesTest {
  private fun assertNear(
    expected: Float,
    actual: Float,
    tolerance: Float = Tolerance,
  ) = assertTrue(abs(expected - actual) < tolerance, "expected $expected but was $actual")

  @Test
  fun pinnedPositions_at0_440_1000_1380_matchTheSite() {
    assertNear(0.38f, frontOffset(0f))
    assertNear(0f, frontOffset(440f))
    assertNear(0.60605f, echoOffset(0, 440f))
    assertNear(1.0702f, echoOffset(1, 440f))
    assertNear(0.11488f, echoOffset(0, 1000f))
    assertNear(0.60814f, echoOffset(4, 1000f))
    assertNear(0.57432f, echoOffset(4, 1380f))
    assertNear(0.75546f, bandProgress(0, 2400f))
  }

  @Test
  fun front_from440_isAtRest() {
    assertNear(0f, frontOffset(440f))
    assertNear(0f, frontOffset(2000f))
    assertNear(1f, frontAlpha(260f))
    assertNear(1f, shine(560f))
  }

  @Test
  fun echoes_atTheStart_eachStartATenthLower() {
    repeat(Echoes) { i ->
      assertNear(1f + 0.1f * i, echoOffset(i, 0f))
      assertNear(0f, echoAlpha(i, 360f + 75f * i))
      assertNear(1f, echoAlpha(i, 500f + 75f * i))
    }
  }

  @Test
  fun echoes_720AfterTheyStart_restOnTheirStep() {
    repeat(Echoes) { i -> assertNear(EchoStep * (i + 1), echoOffset(i, 1080f + 75f * i)) }
    assertNear(EchoStep * Echoes, echoOffset(Echoes - 1, 1380f))
  }

  @Test
  fun topLine_fadesInAndTheGlyphFlickersOn() {
    assertNear(0f, topAlpha(0f))
    assertNear(1f, topAlpha(180f))
    assertFalse(glyphOn(439f))
    assertTrue(glyphOn(450f))
    assertFalse(glyphOn(490f))
    assertTrue(glyphOn(720f))
  }

  @Test
  fun smearSamples_atRestIsOneAndCapsAtSix() {
    assertEquals(1, smearSamples(0f))
    assertEquals(3, smearSamples(3f))
    assertEquals(6, smearSamples(100f))
  }

  @Test
  fun bands_riseOverTheirTime_andTheLastEndsAtTheHandOff() {
    repeat(Bands) { i ->
      assertNear(0f, bandProgress(i, SplashMillis + 55f * i))
      assertNear(1f, bandProgress(i, SplashMillis + 55f * i + 330f))
    }
    assertEquals(2805f, HandOffMillis)
    assertNear(1f, bandProgress(Bands - 1, HandOffMillis))
  }
}
