package com.pocketvcr.core.platform.haptics

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle

internal actual fun platformHaptics(
  scope: CoroutineScope,
  main: CoroutineDispatcher,
): Haptics = IosHaptics(scope, main)

private const val TickIntensity = 0.5
private const val ThudIntensity = 0.9
private const val DoubleTickFirstIntensity = 0.7
private const val DoubleTickSecondIntensity = 0.5
private const val DoubleTickGapMillis = 80L

internal class IosHaptics(
  private val scope: CoroutineScope,
  private val main: CoroutineDispatcher,
) : Haptics {
  private val rigid by lazy { UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleRigid) }
  private val heavy by lazy { UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleHeavy) }
  private val soft by lazy { UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleSoft) }

  override val available: Boolean = true

  override fun play(pattern: HapticPattern) {
    // UIKit's feedback generators are used on the main thread only.
    scope.launch(main) {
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
