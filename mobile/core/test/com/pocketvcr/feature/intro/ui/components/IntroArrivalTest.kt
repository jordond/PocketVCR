package com.pocketvcr.feature.intro.ui.components

import com.pocketvcr.designsystem.motion.FrozenMotionClock
import com.pocketvcr.designsystem.motion.MotionClock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class RunningClock(
  override val nowMillis: Long,
  override val holdsLoops: Boolean = false,
) : MotionClock {
  override val frozen: Boolean = false
}

class IntroArrivalTest {
  @Test
  fun arrival_cancelledPartWay_resumesToTheEnd() {
    assertTrue(arrivalPending(active = true, value = 0.4f))
  }

  @Test
  fun arrival_notStarted_plays() {
    assertTrue(arrivalPending(active = true, value = 0f))
  }

  @Test
  fun arrival_atTheEnd_doesNotPlayAgain() {
    assertFalse(arrivalPending(active = true, value = 1f))
  }

  @Test
  fun arrival_inactive_waits() {
    assertFalse(arrivalPending(active = false, value = 0f))
  }

  @Test
  fun introLoopPhase_playing_countsFromWhenItsCardSettled() {
    val phase = RunningClock(nowMillis = 5_250L).introLoopPhase(5_000L, 1000, rest = 0.7f, playing = true)

    assertEquals(0.25f, phase)
  }

  @Test
  fun introLoopPhase_justSettled_startsFromTheStart() {
    val phase = RunningClock(nowMillis = 5_000L).introLoopPhase(5_000L, 1000, rest = 0.7f, playing = true)

    assertEquals(0f, phase)
  }

  @Test
  fun introLoopPhase_cardNotSettled_holdsAtTheStart() {
    val phase = RunningClock(nowMillis = 5_250L).introLoopPhase(5_000L, 1000, rest = 0.7f, playing = false)

    assertEquals(0f, phase)
  }

  @Test
  fun introLoopPhase_clockFrozen_holdsRest() {
    val clock = FrozenMotionClock(initialMillis = 5_250L)

    assertEquals(0.7f, clock.introLoopPhase(5_000L, 1000, rest = 0.7f, playing = true))
    assertEquals(0.7f, clock.introLoopPhase(5_000L, 1000, rest = 0.7f, playing = false))
  }

  @Test
  fun introLoopPhase_loopsHeld_holdsRest() {
    val phase =
      RunningClock(nowMillis = 5_250L, holdsLoops = true).introLoopPhase(5_000L, 1000, rest = 0.7f, playing = true)

    assertEquals(0.7f, phase)
  }
}
