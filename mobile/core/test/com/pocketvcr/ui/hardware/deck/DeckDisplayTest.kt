package com.pocketvcr.ui.hardware.deck

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DeckDisplayTest {
  private fun keys(
    active: TransportButton?,
    playing: Boolean = false,
  ) = DeckKeys(onCommand = {}, onEject = {}, active = active, playing = playing)

  private fun lit(
    head: Int?,
    tapeIn: Boolean = true,
  ): List<Int> = (0 until RunSegments).filter { runSegmentLit(it, head, tapeIn) }

  @Test
  fun tapeRun_eachKey_isTheWayTheTapeRuns() {
    assertEquals(TapeRun.Still, tapeRun(null))
    assertEquals(TapeRun.Still, tapeRun(keys(active = null)))
    assertEquals(TapeRun.Still, tapeRun(keys(TransportButton.PlayPause, playing = false)))
    assertEquals(TapeRun.Play, tapeRun(keys(TransportButton.PlayPause, playing = true)))
    assertEquals(TapeRun.Forward, tapeRun(keys(TransportButton.FastForward)))
    assertEquals(TapeRun.Reverse, tapeRun(keys(TransportButton.Rewind)))
  }

  @Test
  fun tapeRun_aWind_goesRoundFasterThanPlay() {
    val play = checkNotNull(TapeRun.Play.loopMillis)

    listOf(TapeRun.Forward, TapeRun.Reverse).forEach { assertEquals(true, checkNotNull(it.loopMillis) < play, "$it") }
    assertNull(TapeRun.Still.loopMillis)
  }

  @Test
  fun head_forwards_stepsRoundTheRingAndStaysOnIt() {
    assertEquals(0, TapeRun.Play.head(0f))
    assertEquals(RunSegments / 2, TapeRun.Play.head(0.5f))
    assertEquals(RunSegments - 1, TapeRun.Play.head(1f))
  }

  @Test
  fun head_inReverse_stepsTheOtherWay() {
    assertEquals(-(RunSegments / 2), TapeRun.Reverse.head(0.5f))
  }

  @Test
  fun head_withNoPhase_isNull() {
    assertNull(TapeRun.Still.head(null))
  }

  @Test
  fun runSegmentLit_noTape_lightsNothing() {
    assertEquals(emptyList(), lit(head = 2, tapeIn = false))
    assertEquals(emptyList(), lit(head = null, tapeIn = false))
  }

  @Test
  fun runSegmentLit_aTapeThatIsStill_lightsTheWholeRing() {
    assertEquals((0 until RunSegments).toList(), lit(head = null))
  }

  @Test
  fun runSegmentLit_aTapeThatRuns_lightsAFewFromTheHeadAndWrapsRound() {
    assertEquals(listOf(2, 3, 4), lit(head = 2))
    assertEquals(listOf(0, 1, RunSegments - 1), lit(head = RunSegments - 1))
    assertEquals(RunLit, lit(head = -3).size)
  }
}
