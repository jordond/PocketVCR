package app.bekindrewind.core.platform.haptics

import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.context

internal actual fun platformHaptics(): Haptics = AndroidHaptics

private const val NoRepeat = -1

internal object AndroidHaptics : Haptics {
  private val vibrator: Vibrator? by lazy { FileKit.context.getSystemService(Vibrator::class.java) }

  override val available: Boolean get() = vibrator?.hasVibrator() == true

  override fun play(pattern: HapticPattern) {
    val vibrator = vibrator?.takeIf { it.hasVibrator() } ?: return
    val plan =
      hapticPlan(pattern, Build.VERSION.SDK_INT, vibrator.hasAmplitudeControl()) {
        @Suppress("NewApi")
        vibrator.areAllPrimitivesSupported(it.constant)
      }
    runCatching { vibrator.vibrate(effect(plan)) }
  }

  @Suppress("NewApi")
  private fun effect(plan: HapticPlan): VibrationEffect =
    when (plan) {
      is HapticPlan.Predefined -> {
        VibrationEffect.createPredefined(plan.effect.constant)
      }
      is HapticPlan.OneShot -> {
        VibrationEffect.createOneShot(plan.millis, plan.amplitude ?: VibrationEffect.DEFAULT_AMPLITUDE)
      }
      is HapticPlan.Waveform -> {
        VibrationEffect.createWaveform(plan.timings.toLongArray(), NoRepeat)
      }
      is HapticPlan.Composition -> {
        VibrationEffect
          .startComposition()
          .also { composition ->
            plan.steps.forEach { composition.addPrimitive(it.primitive.constant, it.scale, it.delayMillis) }
          }.compose()
      }
    }

  private val Primitive.constant: Int
    @Suppress("NewApi")
    get() =
      when (this) {
        Primitive.Click -> VibrationEffect.Composition.PRIMITIVE_CLICK
        Primitive.Thud -> VibrationEffect.Composition.PRIMITIVE_THUD
      }

  private val PredefinedEffect.constant: Int
    get() =
      when (this) {
        PredefinedEffect.Tick -> VibrationEffect.EFFECT_TICK
        PredefinedEffect.Click -> VibrationEffect.EFFECT_CLICK
        PredefinedEffect.HeavyClick -> VibrationEffect.EFFECT_HEAVY_CLICK
        PredefinedEffect.DoubleClick -> VibrationEffect.EFFECT_DOUBLE_CLICK
      }
}
