package app.bekindrewind.core.platform.motion

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled
import platform.UIKit.UIAccessibilityReduceMotionStatusDidChangeNotification

internal actual fun platformReducedMotion(): ReducedMotion = IosReducedMotion()

internal class IosReducedMotion : ReducedMotion {
  private val state = MutableStateFlow(UIAccessibilityIsReduceMotionEnabled())

  override val enabled: StateFlow<Boolean> get() = state

  init {
    NSNotificationCenter.defaultCenter.addObserverForName(
      name = UIAccessibilityReduceMotionStatusDidChangeNotification,
      `object` = null,
      queue = NSOperationQueue.mainQueue,
    ) { state.value = UIAccessibilityIsReduceMotionEnabled() }
  }
}
