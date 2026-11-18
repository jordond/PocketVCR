package com.pocketvcr.core.platform.app

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Behind, as the app is before its root is shown, until a test says it comes to the front. */
class FakeAppForeground : AppForeground {
  private val front = MutableStateFlow(false)

  private val arrived = MutableStateFlow(0)

  override val inFront: StateFlow<Boolean> = front
  override val arrivals: StateFlow<Int> = arrived

  fun arrive() {
    front.value = true
    arrived.value += 1
  }

  fun leave() {
    front.value = false
  }
}
