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
    assertNear(0f, swing(0f))
    assertNear(1f, swing(0.5f))
    assertNear(0f, swing(1f))
  }

  @Test
  fun sway_overOneCycle_goesBothWaysAndReturns() {
    assertNear(0f, sway(0f))
    assertNear(1f, sway(0.25f))
    assertNear(-1f, sway(0.75f))
    assertNear(0f, sway(1f))
  }

  @Test
  fun staggered_behindTheStartOfTheCycle_wrapsToItsEnd() {
    assertNear(0.9f, staggered(phase = 0.1f, share = 0.2f))
    assertNear(0.3f, staggered(phase = 0.5f, share = 0.2f))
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
    assertEquals(Squash.None, gulp(0f))
    assertEquals(Squash.None, gulp(0.7f))
  }

  @Test
  fun gulp_asAVideoArrives_isWideAndShort() {
    val squash = gulp(0.78f)

    assertTrue(squash.x > 1f)
    assertTrue(squash.y < 1f)
  }

  @Test
  fun gulp_atTheEndOfTheCycle_isBackAtRest() {
    val squash = gulp(1f)

    assertNear(1f, squash.x)
    assertNear(1f, squash.y)
  }

  /** The loop's phase [beats] after the first video reached the tape. */
  private fun beat(beats: Float): Float = (ThumbnailAtTape + beats / TapeWind.Videos).mod(1f)

  @Test
  fun tapeWind_eachVideoThatLands_windsTheTapeOnAShare() {
    (0 until TapeWind.Videos - 1).forEach { video ->
      assertNear(video.toFloat() / TapeWind.Videos, TapeWind.played(beat(video.toFloat())))
      assertNear((video + 1f) / TapeWind.Videos, TapeWind.played(beat(video + 0.99f)))
    }
  }

  @Test
  fun tapeWind_afterTheLastVideo_windsToTheEndAndRewinds() {
    val last = TapeWind.Videos - 1f

    assertNear(1f, TapeWind.played(beat(last + 0.58f)))
    assertNear(0f, TapeWind.played(beat(last + 0.99f)))
  }

  @Test
  fun tapeWind_played_isTheSameEitherSideOfTheLoop() {
    assertNear(TapeWind.played(0.999f), TapeWind.played(0f))
  }

  @Test
  fun tapeWind_nameWritten_writtenAsTheFirstVideoWindsAndWipedOnceRewound() {
    assertEquals(0f, TapeWind.nameWritten(beat(0f)))
    assertEquals(1f, TapeWind.nameWritten(beat(1.5f)))
    assertEquals(0f, TapeWind.nameWritten(beat(TapeWind.Videos - 0.05f)))
  }

  @Test
  fun tapeWind_gulp_startsAsEachVideoLands() {
    (0 until TapeWind.Videos).forEach { video ->
      assertEquals(Squash.None, gulp(TapeWind.gulpPhase(beat(video - 0.05f))))
      assertTrue(gulp(TapeWind.gulpPhase(beat(video + 0.1f))).x > 1f)
    }
  }

  @Test
  fun deckLoop_step_countsASecondAtATime() {
    assertEquals(0, DeckLoop.step(0f))
    assertEquals(DeckLoop.LoadedStep, DeckLoop.step(0.13f))
    assertEquals(DeckLoop.PlayingStep, DeckLoop.step(DeckLoop.RestPhase))
    assertEquals(DeckLoop.Steps - 1, DeckLoop.step(1f))
  }

  @Test
  fun deckLoop_insertion_startsSeatedSoTheLoopJoins() {
    assertNear(1f, DeckLoop.insertion(0f))
  }

  @Test
  fun deckLoop_insertion_hangsOverTheWellBeforeItDrops() {
    assertEquals(0f, DeckLoop.insertion(0.6f / DeckLoop.Steps))
  }

  @Test
  fun deckLoop_insertion_onceLoaded_isSeated() {
    assertEquals(1f, DeckLoop.insertion(1f / DeckLoop.Steps))
    assertEquals(1f, DeckLoop.insertion(DeckLoop.RestPhase))
  }

  @Test
  fun deckLoop_lid_startsShutSoTheLoopJoins() {
    assertEquals(1f, DeckLoop.lid(0f))
    assertEquals(1f, DeckLoop.lid(0.999f))
  }

  @Test
  fun deckLoop_seated_untilTheLidHasOpenedAndOnceLoaded() {
    assertTrue(DeckLoop.seated(0f))
    assertFalse(DeckLoop.seated(0.5f / DeckLoop.Steps))
    assertTrue(DeckLoop.seated(DeckLoop.RestPhase))
  }

  @Test
  fun deckLoop_lid_isOpenUntilTheTapeIsInAndShutWhileItPlays() {
    assertEquals(0f, DeckLoop.lid(0.5f / DeckLoop.Steps))
    assertEquals(1f, DeckLoop.lid(DeckLoop.RestPhase))
  }
}
