package com.pocketvcr.ui.components

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

private const val Tolerance = 0.001f
private const val FrameMillis = 16L
private const val TickMillis = 48L
private val Runtime = 3.minutes

/** Drives a [ReelMotion] as the player does: a frame every 16 ms, and the position moving every third frame. */
private class Rig(
  private val runtime: Duration = Runtime,
  start: Float = 0.3f,
) {
  val motion = ReelMotion()
  val takeUpAtStart: Float
  val supplyAtStart: Float
  var now = 0L
    private set
  var played = start
    private set

  init {
    motion.advance(now, played, runtime, eased = true)
    takeUpAtStart = motion.takeUpTurns
    supplyAtStart = motion.supplyTurns
  }

  val takeUpTurned: Float get() = motion.takeUpTurns - takeUpAtStart
  val supplyTurned: Float get() = motion.supplyTurns - supplyAtStart

  /** Runs for [millis] with the tape moving at [perSecond] of its length each second. */
  fun run(
    millis: Long,
    perSecond: Float,
  ) {
    val end = now + millis
    var sinceTick = 0L
    while (now < end) {
      now += FrameMillis
      sinceTick += FrameMillis
      if (sinceTick >= TickMillis) {
        played = (played + perSecond * sinceTick / 1000f).coerceIn(0f, 1f)
        sinceTick = 0L
      }
      motion.advance(now, played, runtime, eased = true)
    }
  }
}

class ReelMotionTest {
  @Test
  fun advance_firstFrame_isAtRestWithNoBlur() {
    val rig = Rig()
    assertTrue(rig.motion.resting)
    assertEquals(0f, rig.motion.blur)
  }

  @Test
  fun advance_inPlay_turnsTheHubsSlowlyAndDoesNotBlur() {
    val rig = Rig()
    rig.run(millis = 3000, perSecond = 1f / Runtime.inWholeSeconds)

    assertTrue(rig.takeUpTurned > 0f)
    assertTrue(rig.supplyTurned > 0f)
    assertEquals(0f, rig.motion.blur)
    assertFalse(rig.motion.resting)
  }

  @Test
  fun advance_winding_spinsUpOverAFewHundredMillisecondsAndNotAtOnce() {
    val rig = Rig()
    rig.run(millis = 100, perSecond = 1f / 6f)
    val early = rig.motion.blur
    rig.run(millis = 1200, perSecond = 1f / 6f)

    assertTrue(early < 1f)
    assertEquals(1f, rig.motion.blur)
  }

  @Test
  fun advance_afterTheTapeStops_brakesFasterThanItSpunUp() {
    val rig = Rig()
    rig.run(millis = 1500, perSecond = 1f / 6f)
    val before = rig.motion.takeUpTurns

    rig.run(millis = 1000, perSecond = 0f)

    assertTrue(rig.motion.takeUpTurns > before, "the hub coasts on while it brakes")
    assertEquals(0f, rig.motion.blur)
    assertTrue(rig.motion.resting)
  }

  @Test
  fun advance_rewinding_turnsBothHubsBackwards() {
    val rig = Rig()
    rig.run(millis = 1000, perSecond = -1f / 6f)

    assertTrue(rig.takeUpTurned < 0f)
    assertTrue(rig.supplyTurned < 0f)
  }

  @Test
  fun advance_reachingTheEndOfTheTape_stopsDead() {
    val rig = Rig(start = 0.9f)
    rig.run(millis = 1500, perSecond = 1f / 6f)

    assertEquals(1f, rig.played)
    assertTrue(rig.motion.resting)
    assertEquals(0f, rig.motion.blur)
  }

  @Test
  fun advance_smallerPack_turnsFaster() {
    val rig = Rig(start = 0.1f)
    rig.run(millis = 2000, perSecond = 1f / 60f)

    assertTrue(abs(rig.takeUpTurned) > abs(rig.supplyTurned))
  }

  @Test
  fun advance_onAClockThatDoesNotRun_followsThePositionExactly() {
    val motion = ReelMotion()
    motion.advance(0L, 0.2f, Runtime, eased = false)
    val before = motion.takeUpTurns
    motion.advance(0L, 0.6f, Runtime, eased = false)

    val turned = TapeReels.takeUpTurns(0.6f, Runtime) - TapeReels.takeUpTurns(0.2f, Runtime)
    assertEquals(turned, motion.takeUpTurns - before, Tolerance)
    assertEquals(0f, motion.blur)
    assertTrue(motion.resting)
  }

  @Test
  fun moved_isTrueOnlyWhenThePositionHasChanged() {
    val rig = Rig()
    assertFalse(rig.motion.moved(0.3f, Runtime))
    assertTrue(rig.motion.moved(0.31f, Runtime))
  }

  @Test
  fun advance_wakingFromALongRest_doesNotLeapByTheTimeItRested() {
    val motion = ReelMotion()
    motion.advance(0L, 0.3f, Runtime, eased = true)
    val before = motion.takeUpTurns
    motion.advance(60_000L, 0.3001f, Runtime, eased = true)

    assertEquals(before, motion.takeUpTurns, Tolerance)
  }
}
