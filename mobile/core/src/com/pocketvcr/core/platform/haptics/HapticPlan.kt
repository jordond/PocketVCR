package com.pocketvcr.core.platform.haptics

internal enum class PredefinedEffect { Tick, Click, HeavyClick, DoubleClick }

internal enum class HapticPrimitive { Click, Thud }

internal data class PrimitiveStep(
  val primitive: HapticPrimitive,
  val scale: Float,
  val delayMillis: Int = 0,
)

/**
 * Chosen from what the Android vibrator offers.
 */
internal sealed interface HapticPlan {
  data class Predefined(
    val effect: PredefinedEffect,
  ) : HapticPlan

  /**
   * A null [amplitude] is the device's default.
   */
  data class OneShot(
    val millis: Long,
    val amplitude: Int?,
  ) : HapticPlan

  data class Composition(
    val steps: List<PrimitiveStep>,
  ) : HapticPlan

  data class Waveform(
    val timings: List<Long>,
  ) : HapticPlan
}

private const val PredefinedEffectsApi = 29
private const val PrimitivesApi = 31
private const val TickMillis = 10L
private const val TickAmplitude = 80
private const val ClunkMillis = 30L
private const val MaxAmplitude = 255
private const val ThudMillis = 40L
private const val ThudAmplitude = 120
private const val ClunkThudScale = 0.6f
private const val ClunkThudDelayMillis = 25
private const val SeatingThudScale = 0.8f
private const val DoubleTickPulseMillis = 15L
private const val DoubleTickGapMillis = 60L
private val DoubleTickTimings = listOf(0L, DoubleTickPulseMillis, DoubleTickGapMillis, DoubleTickPulseMillis)

/**
 * [supports] is asked only from API 31 up, where the question exists.
 */
internal fun hapticPlan(
  pattern: HapticPattern,
  sdkInt: Int,
  hasAmplitudeControl: Boolean,
  supports: (HapticPrimitive) -> Boolean,
): HapticPlan {
  val predefined = sdkInt >= PredefinedEffectsApi
  val primitives = sdkInt >= PrimitivesApi
  return when (pattern) {
    HapticPattern.Tick -> {
      if (predefined) {
        HapticPlan.Predefined(PredefinedEffect.Tick)
      } else {
        HapticPlan.OneShot(TickMillis, if (hasAmplitudeControl) TickAmplitude else null)
      }
    }
    HapticPattern.Clunk -> {
      when {
        primitives && supports(HapticPrimitive.Click) && supports(HapticPrimitive.Thud) -> {
          HapticPlan.Composition(
            listOf(
              PrimitiveStep(HapticPrimitive.Click, scale = 1f),
              PrimitiveStep(HapticPrimitive.Thud, ClunkThudScale, ClunkThudDelayMillis),
            ),
          )
        }
        predefined -> {
          HapticPlan.Predefined(PredefinedEffect.HeavyClick)
        }
        else -> {
          HapticPlan.OneShot(ClunkMillis, MaxAmplitude)
        }
      }
    }
    HapticPattern.Thud -> {
      when {
        primitives && supports(HapticPrimitive.Thud) -> {
          HapticPlan.Composition(listOf(PrimitiveStep(HapticPrimitive.Thud, SeatingThudScale)))
        }
        predefined -> {
          HapticPlan.Predefined(PredefinedEffect.Click)
        }
        else -> {
          HapticPlan.OneShot(ThudMillis, ThudAmplitude)
        }
      }
    }
    HapticPattern.DoubleTick -> {
      if (predefined) {
        HapticPlan.Predefined(PredefinedEffect.DoubleClick)
      } else {
        HapticPlan.Waveform(DoubleTickTimings)
      }
    }
  }
}
