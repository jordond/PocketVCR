package app.bekindrewind.core.platform.motion

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

internal actual fun platformReducedMotion(): ReducedMotion = WebReducedMotion()

private fun prefersReducedMotion(): Boolean = js("window.matchMedia('(prefers-reduced-motion: reduce)').matches")

private fun onReducedMotionChange(callback: () -> Unit): Unit =
  js("window.matchMedia('(prefers-reduced-motion: reduce)').addEventListener('change', () => callback())")

internal class WebReducedMotion : ReducedMotion {
  private val state = MutableStateFlow(prefersReducedMotion())

  override val enabled: StateFlow<Boolean> get() = state

  init {
    onReducedMotionChange { state.value = prefersReducedMotion() }
  }
}
