package app.bekindrewind.feature.intro.ui.components

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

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
}
