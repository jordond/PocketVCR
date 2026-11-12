package app.bekindrewind.core.platform.haptics

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle

internal actual fun platformHaptics(): Haptics = IosHaptics

private const val TickIntensity = 0.5
private const val ThudIntensity = 0.9
private const val DoubleTickFirstIntensity = 0.7
private const val DoubleTickSecondIntensity = 0.5
private const val DoubleTickGapMillis = 80L

internal object IosHaptics : Haptics {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

  private val rigid by lazy { UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleRigid) }
  private val heavy by lazy { UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleHeavy) }
  private val soft by lazy { UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleSoft) }

  override val available: Boolean = true

  override fun play(pattern: HapticPattern) {
    scope.launch {
      when (pattern) {
        HapticPattern.Tick -> {
          impact(rigid, TickIntensity)
        }
        HapticPattern.Clunk -> {
          heavy.impactOccurred()
          heavy.prepare()
        }
        HapticPattern.Thud -> {
          impact(soft, ThudIntensity)
        }
        HapticPattern.DoubleTick -> {
          impact(rigid, DoubleTickFirstIntensity)
          delay(DoubleTickGapMillis)
          impact(rigid, DoubleTickSecondIntensity)
        }
      }
    }
  }

  private fun impact(
    generator: UIImpactFeedbackGenerator,
    intensity: Double,
  ) {
    generator.impactOccurredWithIntensity(intensity)
    generator.prepare()
  }
}
