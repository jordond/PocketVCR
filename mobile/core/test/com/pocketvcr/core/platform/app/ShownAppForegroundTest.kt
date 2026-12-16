package com.pocketvcr.core.platform.app

import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

private val Tick = 1.milliseconds

class ShownAppForegroundTest {
  private fun TestScope.shownOnce() =
    ShownAppForeground(backgroundScope).also {
      it.shown()
      runCurrent()
    }

  @Test
  fun shown_theFirstTime_isInFrontAndIsAnArrival() =
    runTest {
      val foreground = ShownAppForeground(backgroundScope)
      runCurrent()
      assertFalse(foreground.inFront.value)
      assertEquals(0, foreground.arrivals.value)

      foreground.shown()
      runCurrent()

      assertTrue(foreground.inFront.value)
      assertEquals(1, foreground.arrivals.value)
    }

  @Test
  fun hidden_andShownAgainWithinTheGrace_staysInFrontAndIsNoArrival() =
    runTest {
      val foreground = shownOnce()

      foreground.hidden()
      assertFalse(foreground.showing.value)
      advanceTimeBy(BackgroundGrace - Tick)
      assertTrue(foreground.inFront.value)
      foreground.shown()
      advanceTimeBy(BackgroundGrace * 2)

      assertTrue(foreground.inFront.value)
      assertEquals(1, foreground.arrivals.value)
    }

  @Test
  fun hidden_andShownAgainAtOnce_isNoArrival() =
    runTest {
      val foreground = shownOnce()

      foreground.hidden()
      foreground.shown()
      advanceTimeBy(BackgroundGrace * 2)

      assertTrue(foreground.inFront.value)
      assertEquals(1, foreground.arrivals.value)
    }

  @Test
  fun hidden_forLongerThanTheGrace_isBehindAndTheReturnIsAnArrival() =
    runTest {
      val foreground = shownOnce()

      foreground.hidden()
      advanceTimeBy(BackgroundGrace + Tick)
      assertFalse(foreground.inFront.value)
      foreground.shown()
      runCurrent()

      assertTrue(foreground.inFront.value)
      assertEquals(2, foreground.arrivals.value)
    }
}
