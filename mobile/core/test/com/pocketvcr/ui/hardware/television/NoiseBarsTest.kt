package com.pocketvcr.ui.hardware.television

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val Tolerance = 0.0001f
private const val Fields = 120

class NoiseBarsTest {
  private fun search(rate: Float): NoiseBars = assertNotNull(NoiseBars.search(rate))

  private fun assertNear(
    expected: Float,
    actual: Float,
  ) = assertTrue(abs(expected - actual) < Tolerance, "expected $expected, was $actual")

  @Test
  fun searchBarCount_forwards_isHalfOfTheSpeedLessOne() {
    assertEquals(listOf(1, 2, 3), listOf(3f, 5f, 7f).map(NoiseBars::searchBarCount))
  }

  @Test
  fun searchBarCount_inReverse_isHalfOfTheSpeedPlusOne() {
    assertEquals(listOf(2, 3, 4), listOf(-3f, -5f, -7f).map(NoiseBars::searchBarCount))
  }

  @Test
  fun search_atPlaySpeed_hasNoBars() {
    assertNull(NoiseBars.search(1f))
  }

  @Test
  fun search_atAnySpeed_hasBarsOfATwoHeadDeck() {
    listOf(3f, 7f, -3f, -7f).forEach { rate ->
      assertTrue(search(rate).thickness in 0.08f..0.12f, "thickness at $rate")
    }
  }

  @Test
  fun search_inReverse_driftsTheOtherWay() {
    assertTrue(search(7f).drift > 0f)
    assertEquals(-search(7f).drift, search(-7f).drift)
  }

  @Test
  fun search_drift_isBetweenOneAndFivePercentOfTheHeightASecond() {
    assertTrue(abs(search(-3f).drift) in 0.01f..0.05f)
  }

  @Test
  fun center_ofSeveralBars_isEvenlySpaced() {
    val bars = search(-7f)

    val centers = List(bars.count) { bars.center(it, travelled = 0f) }

    assertEquals(4, centers.size)
    centers.zipWithNext().forEach { (above, below) -> assertNear(0.25f, below - above) }
    assertNear(0.125f, centers.first())
  }

  @Test
  fun center_afterDrifting_movesByTheDistanceTravelled() {
    val bars = search(3f)

    assertNear(0.5f, bars.center(0, travelled = 0f))
    assertNear(0.6f, bars.center(0, travelled = 0.1f))
  }

  @Test
  fun center_driftedPastAnEdge_wrapsIntoThePicture() {
    val bars = search(3f)

    assertNear(0.2f, bars.center(0, travelled = 0.7f))
    assertNear(0.9f, bars.center(0, travelled = -0.6f))
    assertNear(bars.center(0, travelled = 0f), bars.center(0, travelled = 1f))
  }

  @Test
  fun top_withoutJitter_isHalfAThicknessAboveTheCenter() {
    val bars = NoiseBars(count = 2, thickness = 0.1f, jitterLines = 0)

    assertNear(0.2f, bars.top(0, travelled = 0f, field = 3))
    assertNear(0.7f, bars.top(1, travelled = 0f, field = 3))
  }

  @Test
  fun pause_isOneBarThatHoldsItsPlace() {
    assertEquals(1, NoiseBars.Pause.count)
    assertEquals(0f, NoiseBars.Pause.drift)
    assertTrue(NoiseBars.Pause.thickness in 0.08f..0.12f)
  }

  @Test
  fun pause_jitter_isThreeLinesAtMostAndNotStill() {
    val jitters = List(Fields) { NoiseBars.Pause.jitter(0, it) }

    assertEquals(setOf(-3, -2, -1, 0, 1, 2, 3), jitters.toSet())
  }

  @Test
  fun top_inPause_shiversByThreeLinesAroundItsPlace() {
    val still = NoiseBars.Pause.center(0, travelled = 0f) - NoiseBars.Pause.thickness / 2
    val line = 1f / PictureLines

    repeat(Fields) { field ->
      val moved = abs(NoiseBars.Pause.top(0, travelled = 0f, field = field) - still)
      assertTrue(moved < 3 * line + Tolerance, "moved $moved in field $field")
    }
  }

  @Test
  fun search_jitter_isTwoLinesAtMost() {
    val bars = search(7f)

    val jitters = List(Fields) { field -> List(bars.count) { bars.jitter(it, field) } }.flatten()

    assertTrue(jitters.all { it in -2..2 })
    assertTrue(jitters.toSet().size > 1)
  }

  @Test
  fun scramble_isHeavierThanSearchAndRolls() {
    val search = search(-7f)

    assertTrue(NoiseBars.Scramble.count * NoiseBars.Scramble.thickness > search.count * search.thickness)
    assertTrue(NoiseBars.Scramble.jitterLines > search.jitterLines)
    assertTrue(abs(NoiseBars.Scramble.drift) > 1f)
  }

  @Test
  fun lockIn_isTwoBarsThatRollOffThePicture() {
    assertEquals(2, NoiseBars.LockIn.count)
    assertTrue(NoiseBars.LockIn.drift > 1f)
    assertTrue(NoiseBars.LockIn.jitterLines > search(-7f).jitterLines)
  }

  @Test
  fun noiseUnit_forAnyInput_isBetweenZeroAndOne() {
    repeat(Fields) { a ->
      repeat(8) { b -> assertTrue(noiseUnit(a, b, -a) in 0f..1f) }
    }
  }

  @Test
  fun streakRows_aBarOfSomeRows_isRoundedUp() {
    assertEquals(3, streakRows(height = 10f, rowHeight = 4f))
  }

  @Test
  fun streakRows_aPictureWithNoHeight_isNone() {
    assertEquals(0, streakRows(height = 10f, rowHeight = 0f))
    assertEquals(0, streakRows(height = 0f, rowHeight = 0f))
    assertEquals(0, streakRows(height = Float.NaN, rowHeight = 4f))
  }
}
