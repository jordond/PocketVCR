package com.pocketvcr.core.platform.haptics

import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.platform.app.AppContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope

internal actual fun platformHaptics(
  scope: CoroutineScope,
  main: CoroutineDispatcher,
): Haptics = AndroidHaptics

private const val NoRepeat = -1
private val Log = Logger.withTag("Haptics")

internal object AndroidHaptics : Haptics {
  private val vibrator: Vibrator? by lazy { AppContext.context.getSystemService(Vibrator::class.java) }

  override val available: Boolean get() = vibrator?.hasVibrator() == true

  override fun play(pattern: HapticPattern) {
    val vibrator = vibrator?.takeIf { it.hasVibrator() } ?: return
    val plan =
      hapticPlan(pattern, Build.VERSION.SDK_INT, vibrator.hasAmplitudeControl()) {
        @Suppress("NewApi")
        vibrator.areAllPrimitivesSupported(it.constant)
      }
    nullOnFailure(Log, "Could not vibrate", Severity.Debug) { vibrator.vibrate(effect(plan)) }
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

  private val HapticPrimitive.constant: Int
    @Suppress("NewApi")
    get() =
      when (this) {
        HapticPrimitive.Click -> VibrationEffect.Composition.PRIMITIVE_CLICK
        HapticPrimitive.Thud -> VibrationEffect.Composition.PRIMITIVE_THUD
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
