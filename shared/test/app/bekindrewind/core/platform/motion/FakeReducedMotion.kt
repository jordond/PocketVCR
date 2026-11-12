package app.bekindrewind.core.platform.motion

import kotlinx.coroutines.flow.MutableStateFlow

class FakeReducedMotion(
  initial: Boolean = false,
) : ReducedMotion {
  override val enabled = MutableStateFlow(initial)
}
