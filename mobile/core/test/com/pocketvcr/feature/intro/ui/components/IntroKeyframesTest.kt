package com.pocketvcr.feature.intro.ui.components

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val Tolerance = 0.001f

class IntroKeyframesTest {
  private fun assertNear(
    expected: Float,
    actual: Float,
  ) = assertTrue(abs(expected - actual) < Tolerance, "expected $expected but was $actual")

  @Test
  fun swing_overOneCycle_risesToOneAndReturns() {
    assertNear(0f, loopSwing(0f))
    assertNear(1f, loopSwing(0.5f))
    assertNear(0f, loopSwing(1f))
  }

  @Test
  fun sway_overOneCycle_goesBothWaysAndReturns() {
    assertNear(0f, loopSway(0f))
    assertNear(1f, loopSway(0.25f))
    assertNear(-1f, loopSway(0.75f))
    assertNear(0f, loopSway(1f))
  }

  @Test
  fun staggered_behindTheStartOfTheCycle_wrapsToItsEnd() {
    assertNear(0.9f, staggeredPhase(phase = 0.1f, share = 0.2f))
    assertNear(0.3f, staggeredPhase(phase = 0.5f, share = 0.2f))
  }

  @Test
  fun thumbnailFlight_atTheStart_isFarAwayAndUnseen() {
    val flight = thumbnailFlight(0f)

    assertEquals(1f, flight.reach)
    assertEquals(1f, flight.turn)
    assertEquals(0f, flight.alpha)
  }

  @Test
  fun thumbnailFlight_overTheTape_isAtTheTopOfItsArc() {
    val flight = thumbnailFlight(0.5f)

    assertNear(1f, flight.lift)
    assertNear(0f, flight.turn)
    assertEquals(1f, flight.alpha)
  }

  @Test
  fun thumbnailFlight_afterItReachesTheTape_staysGone() {
    listOf(0.8f, 0.9f, 1f).forEach { phase ->
      val flight = thumbnailFlight(phase)

      assertEquals(0f, flight.reach)
      assertEquals(0f, flight.alpha)
    }
  }

  @Test
  fun copyFlight_atTheStart_isSmallInTheMiddleAndUnseen() {
    val flight = copyFlight(0f)

    assertEquals(0f, flight.reach)
    assertEquals(0f, flight.alpha)
    assertTrue(flight.scale < 1f)
  }

  @Test
  fun copyFlight_midWay_isSeen() {
    assertEquals(1f, copyFlight(0.5f).alpha)
  }

  @Test
  fun copyFlight_atTheEnd_isFullSizeFarAwayAndUnseen() {
    val flight = copyFlight(1f)

    assertNear(1f, flight.reach)
    assertNear(1f, flight.scale)
    assertEquals(0f, flight.alpha)
  }

  @Test
  fun gulp_beforeAVideoArrives_isAtRest() {
    assertEquals(CassetteSquash.None, cassetteGulp(0f))
    assertEquals(CassetteSquash.None, cassetteGulp(0.7f))
  }

  @Test
  fun gulp_asAVideoArrives_isWideAndShort() {
    val squash = cassetteGulp(0.78f)

    assertTrue(squash.x > 1f)
    assertTrue(squash.y < 1f)
  }

  @Test
  fun gulp_atTheEndOfTheCycle_isBackAtRest() {
    val squash = cassetteGulp(1f)

    assertNear(1f, squash.x)
    assertNear(1f, squash.y)
  }

  private fun phaseAfterFirstVideo(beats: Float): Float = (ThumbnailAtTape + beats / TapeWind.Videos).mod(1f)

  @Test
  fun tapeWind_eachVideoThatLands_windsTheTapeOnAShare() {
    (0 until TapeWind.Videos - 1).forEach { video ->
      assertNear(video.toFloat() / TapeWind.Videos, TapeWind.played(phaseAfterFirstVideo(video.toFloat())))
      assertNear((video + 1f) / TapeWind.Videos, TapeWind.played(phaseAfterFirstVideo(video + 0.99f)))
    }
  }

  @Test
  fun tapeWind_afterTheLastVideo_windsToTheEndAndRewinds() {
    val last = TapeWind.Videos - 1f

    assertNear(1f, TapeWind.played(phaseAfterFirstVideo(last + 0.58f)))
    assertNear(0f, TapeWind.played(phaseAfterFirstVideo(last + 0.99f)))
  }

  @Test
  fun tapeWind_played_isTheSameEitherSideOfTheLoop() {
    assertNear(TapeWind.played(0.999f), TapeWind.played(0f))
  }

  @Test
  fun tapeWind_nameWritten_writtenAsTheFirstVideoWindsAndWipedOnceRewound() {
    assertEquals(0f, TapeWind.nameWritten(phaseAfterFirstVideo(0f)))
    assertEquals(1f, TapeWind.nameWritten(phaseAfterFirstVideo(1.5f)))
    assertEquals(0f, TapeWind.nameWritten(phaseAfterFirstVideo(TapeWind.Videos - 0.05f)))
  }

  @Test
  fun tapeWind_gulp_startsAsEachVideoLands() {
    (0 until TapeWind.Videos).forEach { video ->
      assertEquals(CassetteSquash.None, cassetteGulp(TapeWind.gulpPhase(phaseAfterFirstVideo(video - 0.05f))))
      assertTrue(cassetteGulp(TapeWind.gulpPhase(phaseAfterFirstVideo(video + 0.1f))).x > 1f)
    }
  }

  @Test
  fun deckCardLoop_step_countsASecondAtATime() {
    assertEquals(0, DeckCardLoop.step(0f))
    assertEquals(DeckCardLoop.LoadedStep, DeckCardLoop.step(0.13f))
    assertEquals(DeckCardLoop.PlayingStep, DeckCardLoop.step(DeckCardLoop.RestPhase))
    assertEquals(DeckCardLoop.Steps - 1, DeckCardLoop.step(1f))
  }

  @Test
  fun deckCardLoop_insertion_startsSeatedSoTheLoopJoins() {
    assertNear(1f, DeckCardLoop.insertion(0f))
  }

  @Test
  fun deckCardLoop_insertion_hangsOverTheWellBeforeItDrops() {
    assertEquals(0f, DeckCardLoop.insertion(0.6f / DeckCardLoop.Steps))
  }

  @Test
  fun deckCardLoop_insertion_onceLoaded_isSeated() {
    assertEquals(1f, DeckCardLoop.insertion(1f / DeckCardLoop.Steps))
    assertEquals(1f, DeckCardLoop.insertion(DeckCardLoop.RestPhase))
  }

  @Test
  fun deckCardLoop_lid_startsShutSoTheLoopJoins() {
    assertEquals(1f, DeckCardLoop.lid(0f))
    assertEquals(1f, DeckCardLoop.lid(0.999f))
  }

  @Test
  fun deckCardLoop_seated_untilTheLidHasOpenedAndOnceLoaded() {
    assertTrue(DeckCardLoop.seated(0f))
    assertFalse(DeckCardLoop.seated(0.5f / DeckCardLoop.Steps))
    assertTrue(DeckCardLoop.seated(DeckCardLoop.RestPhase))
  }

  @Test
  fun deckCardLoop_lid_isOpenUntilTheTapeIsInAndShutWhileItPlays() {
    assertEquals(0f, DeckCardLoop.lid(0.5f / DeckCardLoop.Steps))
    assertEquals(1f, DeckCardLoop.lid(DeckCardLoop.RestPhase))
  }
}
