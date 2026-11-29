package com.pocketvcr.ui.hardware.cassette

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val Tolerance = 0.01f
private const val HalfwayShareOfFull = 0.74f
private const val SecondsPerTurnWhenEmpty = 2.45f
private const val SecondsPerTurnWhenFull = 8.1f

class TapeReelsTest {
  @Test
  fun takeUpRadius_atStart_isTheHub() {
    assertEquals(TapeReels.HubRadiusMm, TapeReels.takeUpRadiusMm(0f), Tolerance)
    assertEquals(TapeReels.FullRadiusMm, TapeReels.supplyRadiusMm(0f), Tolerance)
  }

  @Test
  fun takeUpRadius_atEnd_isFull() {
    assertEquals(TapeReels.FullRadiusMm, TapeReels.takeUpRadiusMm(1f), Tolerance)
    assertEquals(TapeReels.HubRadiusMm, TapeReels.supplyRadiusMm(1f), Tolerance)
  }

  @Test
  fun packRadii_atHalfway_areEqualAndAboutThreeQuartersOfFull() {
    val takeUp = TapeReels.takeUpRadiusMm(0.5f)
    assertEquals(takeUp, TapeReels.supplyRadiusMm(0.5f), Tolerance)
    assertEquals(HalfwayShareOfFull, takeUp / TapeReels.FullRadiusMm, Tolerance)
  }

  @Test
  fun packRadii_outsideTheTape_areClamped() {
    assertEquals(TapeReels.HubRadiusMm, TapeReels.takeUpRadiusMm(-1f), Tolerance)
    assertEquals(TapeReels.FullRadiusMm, TapeReels.takeUpRadiusMm(2f), Tolerance)
  }

  @Test
  fun packAreas_atAnyPosition_addUpToOneFullPack() {
    val hubArea = TapeReels.HubRadiusMm * TapeReels.HubRadiusMm
    val fullArea = TapeReels.FullRadiusMm * TapeReels.FullRadiusMm
    listOf(0f, 0.1f, 0.37f, 0.5f, 0.82f, 1f).forEach { played ->
      val takeUp = TapeReels.takeUpRadiusMm(played)
      val supply = TapeReels.supplyRadiusMm(played)
      val tape = takeUp * takeUp + supply * supply - 2 * hubArea
      assertTrue(abs(tape - (fullArea - hubArea)) < 1f, "at $played the packs hold $tape")
    }
  }

  @Test
  fun takeUpTurns_atStartOfPlay_isAboutOneTurnEveryTwoAndAHalfSeconds() {
    val runtime = 120.minutes
    val oneSecond = (1.seconds / runtime).toFloat()
    val turns = TapeReels.takeUpTurns(oneSecond, runtime)
    assertEquals(1f / SecondsPerTurnWhenEmpty, turns, Tolerance)
  }

  @Test
  fun supplyTurns_atStartOfPlay_isAboutOneTurnEveryEightSeconds() {
    val runtime = 120.minutes
    val oneSecond = (1.seconds / runtime).toFloat()
    val turns = TapeReels.supplyTurns(oneSecond, runtime)
    assertEquals(1f / SecondsPerTurnWhenFull, turns, Tolerance)
  }

  @Test
  fun turns_overTheWholeTape_areEqualForBothReels() {
    val runtime = 3.minutes
    assertEquals(
      TapeReels.takeUpTurns(1f, runtime),
      TapeReels.supplyTurns(1f, runtime),
      Tolerance,
    )
  }

  @Test
  fun turns_asTheTapePlays_neverRunBackwards() {
    val runtime = 3.minutes
    val positions = (0..100).map { it / 100f }
    positions.zipWithNext().forEach { (before, after) ->
      assertTrue(TapeReels.takeUpTurns(after, runtime) > TapeReels.takeUpTurns(before, runtime))
      assertTrue(TapeReels.supplyTurns(after, runtime) > TapeReels.supplyTurns(before, runtime))
    }
  }

  @Test
  fun turns_forALongerRuntime_areMoreForTheSamePosition() {
    assertTrue(TapeReels.takeUpTurns(0.5f, 60.minutes) > TapeReels.takeUpTurns(0.5f, 3.minutes))
  }
}

class CassetteLabelTest {
  @Test
  fun lineReveal_partWay_writesTheFirstLineBeforeTheSecond() {
    assertEquals(listOf(50f, 0f), lineReveal(listOf(100f, 60f), 0.3125f))
    assertEquals(listOf(100f, 20f), lineReveal(listOf(100f, 60f), 0.75f))
  }

  @Test
  fun lineReveal_atTheEnds_writesNothingOrEverything() {
    assertEquals(listOf(0f, 0f), lineReveal(listOf(100f, 60f), 0f))
    assertEquals(listOf(100f, 60f), lineReveal(listOf(100f, 60f), 1f))
    assertEquals(listOf(100f, 60f), lineReveal(listOf(100f, 60f), 3f))
  }

  @Test
  fun packRadius_ofAnEmptyAndAFullPack_isTheHubAndTheFullRadius() {
    assertEquals(TapeReels.HubRadiusMm, TapeReels.packRadiusMm(0f), Tolerance)
    assertEquals(TapeReels.FullRadiusMm, TapeReels.packRadiusMm(1f), Tolerance)
  }
}
