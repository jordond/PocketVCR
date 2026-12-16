package com.pocketvcr.core.platform.app

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Behind, as before the root is shown, until a test brings it to the front.
 */
internal class FakeAppForeground : AppForeground {
  private val shownNow = MutableStateFlow(false)

  private val front = MutableStateFlow(false)

  private val arrived = MutableStateFlow(0)

  override val showing: StateFlow<Boolean> = shownNow
  override val inFront: StateFlow<Boolean> = front
  override val arrivals: StateFlow<Int> = arrived

  fun arrive() {
    shownNow.value = true
    front.value = true
    arrived.value += 1
  }

  /**
   * Stops being shown, with the grace before it counts as behind still running.
   */
  fun hide() {
    shownNow.value = false
  }

  fun leave() {
    shownNow.value = false
    front.value = false
  }
}
