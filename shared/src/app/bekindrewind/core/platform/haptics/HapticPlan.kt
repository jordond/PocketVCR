package app.bekindrewind.core.platform.haptics

internal enum class PredefinedEffect { Tick, Click, HeavyClick, DoubleClick }

internal enum class Primitive { Click, Thud }

internal data class PrimitiveStep(
  val primitive: Primitive,
  val scale: Float,
  val delayMillis: Int = 0,
)

/** What an Android vibrator is asked to do, chosen from what the device offers. */
internal sealed interface HapticPlan {
  data class Predefined(
    val effect: PredefinedEffect,
  ) : HapticPlan

  /** A null [amplitude] is the device's default one. */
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

/** [supports] is asked only from API 31 up, where the question exists. */
internal fun hapticPlan(
  pattern: HapticPattern,
  sdkInt: Int,
  hasAmplitudeControl: Boolean,
  supports: (Primitive) -> Boolean,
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
        primitives && supports(Primitive.Click) && supports(Primitive.Thud) -> {
          HapticPlan.Composition(
            listOf(
              PrimitiveStep(Primitive.Click, scale = 1f),
              PrimitiveStep(Primitive.Thud, ClunkThudScale, ClunkThudDelayMillis),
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
        primitives && supports(Primitive.Thud) -> {
          HapticPlan.Composition(listOf(PrimitiveStep(Primitive.Thud, SeatingThudScale)))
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
