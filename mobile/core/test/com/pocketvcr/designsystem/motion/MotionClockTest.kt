package com.pocketvcr.designsystem.motion

import androidx.compose.animation.core.LinearEasing
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class MotionClockTest {
  @Test
  fun loopPhaseAt_atDuration_wrapsToZero() {
    assertEquals(0f, loopPhaseAt(1000L, 1000, LinearEasing))
    assertEquals(0.25f, loopPhaseAt(1250L, 1000, LinearEasing))
  }

  @Test
  fun loopPhaseAt_frozenTime_givesFixedPhase() {
    val clock = FrozenMotionClock(500L)
    assertEquals(0.5f, loopPhaseAt(clock.nowMillis, 1000, LinearEasing))
    assertEquals(0.5f, loopPhaseAt(clock.nowMillis, 1000, LinearEasing))
  }

  @Test
  fun loopPhaseAt_zeroDuration_isZero() {
    assertEquals(0f, loopPhaseAt(500L, 0, LinearEasing))
  }

  @Test
  fun loopPhaseAt_negativeTime_staysInRange() {
    assertEquals(0.75f, loopPhaseAt(-250L, 1000, LinearEasing))
  }

  @Test
  fun progressSince_beforeStart_isZero() {
    assertEquals(0f, FrozenMotionClock(50L).progressSince(100L, 1.seconds))
  }

  @Test
  fun progressSince_midway_isFraction() {
    assertEquals(0.5f, FrozenMotionClock(600L).progressSince(100L, 1.seconds))
  }

  @Test
  fun progressSince_afterLength_clampsToOne() {
    assertEquals(1f, FrozenMotionClock(5000L).progressSince(100L, 1.seconds))
  }

  @Test
  fun progressSince_zeroLength_isOnceStarted() {
    assertEquals(0f, FrozenMotionClock(100L).progressSince(100L, 0.milliseconds))
    assertEquals(1f, FrozenMotionClock(101L).progressSince(100L, 0.milliseconds))
  }

  @Test
  fun frozenMotionClock_setTime_isRead() {
    val clock = FrozenMotionClock()
    clock.nowMillis = 300L
    assertEquals(0.3f, clock.progressSince(0L, 1.seconds))
  }
}

private class HeldLoopsClock(
  override val nowMillis: Long,
) : MotionClock {
  override val frozen: Boolean = true
  override val holdsLoops: Boolean = true
}

class MotionClockLoopPhaseTest {
  @Test
  fun loopPhase_loopsHeldWithFrozenPhase_holdsFrozenPhase() {
    assertEquals(0.4f, HeldLoopsClock(700L).loopPhase(1000, LinearEasing, 0.4f))
  }

  @Test
  fun loopPhase_loopsHeldWithoutFrozenPhase_isZero() {
    assertEquals(0f, HeldLoopsClock(700L).loopPhase(1000, LinearEasing, null))
  }

  @Test
  fun loopPhase_fixedClockWithFrozenPhase_frozenPhaseWins() {
    assertEquals(0.4f, FrozenMotionClock(700L).loopPhase(1000, LinearEasing, 0.4f))
  }

  @Test
  fun loopPhase_fixedClockWithoutFrozenPhase_followsTime() {
    assertEquals(0.7f, FrozenMotionClock(700L).loopPhase(1000, LinearEasing, null))
  }
}
