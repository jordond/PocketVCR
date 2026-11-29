package com.pocketvcr.core.platform.motion

import kotlinx.coroutines.flow.MutableStateFlow

internal class FakeReducedMotion(
  initial: Boolean = false,
) : ReducedMotion {
  override val enabled = MutableStateFlow(initial)
}
