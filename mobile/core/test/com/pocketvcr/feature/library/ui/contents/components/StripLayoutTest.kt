package com.pocketvcr.feature.library.ui.contents.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

internal class StripLayoutTest {
  private val lengths = listOf(10.seconds, 16.seconds, 8.seconds)

  private fun places(
    widths: List<Float>,
    starts: List<Duration?>,
    lengths: List<Duration>,
  ) = stripPlaces(widths, starts, lengths, gap = 4f)

  @Test
  fun stripWidths_atAScale_matchEachVideosLength() {
    assertEquals(listOf(100f, 160f, 80f), stripWidths(lengths, minWidth = 48f, pxPerSecond = 10f))
  }

  @Test
  fun stripWidths_aShortVideo_isNeverNarrowerThanTheMinimum() {
    assertEquals(listOf(48f, 600f), stripWidths(listOf(2.seconds, 1.minutes), minWidth = 48f, pxPerSecond = 10f))
  }

  @Test
  fun stripScale_videosThatFit_fillTheRoom() {
    val scale = stripScale(lengths, available = 340f, minWidth = 48f)

    assertEquals(10f, scale)
    assertEquals(340f, stripWidths(lengths, 48f, scale).sum())
  }

  @Test
  fun stripScale_aShortVideoAmongLongOnes_takesItsMinimumAndTheRestShareWhatIsLeft() {
    val mixed = listOf(2.seconds, 2.minutes, 3.minutes)

    val widths = stripWidths(mixed, 48f, stripScale(mixed, available = 348f, minWidth = 48f))

    assertEquals(listOf(48f, 120f, 180f), widths)
  }

  @Test
  fun stripScale_moreVideosThanFit_isZeroSoEachTakesTheMinimumAndTheStripScrolls() {
    val many = List(12) { 30.seconds }

    val scale = stripScale(many, available = 340f, minWidth = 48f)

    assertEquals(0f, scale)
    assertEquals(List(12) { 48f }, stripWidths(many, 48f, scale))
  }

  @Test
  fun stripPlaces_blocks_standAGapApart() {
    val places = places(listOf(100f, 160f, 80f), listOf(0.seconds, 10.seconds, 26.seconds), lengths)

    assertEquals(listOf(0f, 104f, 268f), places.map { it.x })
    assertEquals(348f, places.extent)
  }

  @Test
  fun xAt_aTimeInsideAVideo_fallsThatShareOfTheWayAcrossItsBlock() {
    val places = places(listOf(100f, 160f, 80f), listOf(0.seconds, 10.seconds, 26.seconds), lengths)

    assertEquals(0f, places.xAt(Duration.ZERO))
    assertEquals(104f, places.xAt(10.seconds))
    assertEquals(184f, places.xAt(18.seconds))
    assertEquals(348f, places.xAt(1.minutes))
  }

  @Test
  fun xAt_aVideoThatDoesNotPlay_isPassed() {
    val places =
      places(
        widths = listOf(100f, 52f, 80f),
        starts = listOf(0.seconds, null, 10.seconds),
        lengths = listOf(10.seconds, Duration.ZERO, 8.seconds),
      )

    assertEquals(160f, places.xAt(10.seconds))
    assertEquals(2, places.indexAt(10.seconds))
    assertEquals(10.seconds, places.timeAt(120f))
  }

  @Test
  fun timeAt_aPlaceAcrossABlock_isTheTimeXAtPutsThere() {
    val places = places(listOf(100f, 160f, 80f), listOf(0.seconds, 10.seconds, 26.seconds), lengths)

    assertEquals(18.seconds, places.timeAt(184f))
    assertEquals(Duration.ZERO, places.timeAt(-20f))
    assertEquals(34.seconds, places.timeAt(900f))
  }

  @Test
  fun indexAt_noVideoPlays_isNull() {
    assertNull(places(listOf(52f), listOf(null), listOf(Duration.ZERO)).indexAt(Duration.ZERO))
  }

  @Test
  fun rulerStep_aScale_isTheShortestStepWhoseMarksKeepApart() {
    assertEquals(10.seconds, rulerStep(pxPerSecond = 10f, minGap = 64f))
    assertEquals(1.minutes, rulerStep(pxPerSecond = 1.2f, minGap = 64f))
    assertEquals(30.minutes, rulerStep(pxPerSecond = 0.001f, minGap = 64f))
  }

  @Test
  fun rulerMarks_overTheTape_standAtEachStepAndLeaveOutOnesTooClose() {
    val places = places(listOf(100f, 160f, 80f), listOf(0.seconds, 10.seconds, 26.seconds), lengths)

    val marks = places.rulerMarks(total = 34.seconds, step = 10.seconds, minGap = 64f)

    assertEquals(listOf(0.seconds, 10.seconds, 20.seconds, 30.seconds), marks.map { it.first })
    assertEquals(listOf(0f, 104f, 204f, 308f), marks.map { it.second })
    assertEquals(
      listOf(0.seconds, 20.seconds),
      places.rulerMarks(total = 34.seconds, step = 10.seconds, minGap = 150f).map { it.first },
    )
  }
}
