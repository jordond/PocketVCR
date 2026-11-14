package com.pocketvcr.ui.components.takeover

import androidx.compose.animation.core.SpringSpec
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

private const val MillisPerSecond = 1000f
private const val HalfTurnDegrees = 180f

/** How far [value] has got from [start] to [end], clamped to 0..1. */
internal fun segment(
  value: Float,
  start: Float,
  end: Float,
): Float =
  when {
    end <= start -> if (value >= end) 1f else 0f
    else -> ((value - start) / (end - start)).coerceIn(0f, 1f)
  }

internal fun mix(
  start: Float,
  end: Float,
  fraction: Float,
): Float = start + (end - start) * fraction

internal fun easeIn(fraction: Float): Float = fraction * fraction * fraction

internal fun easeBoth(fraction: Float): Float =
  if (fraction < 0.5f) {
    4f * fraction * fraction * fraction
  } else {
    val back = -2f * fraction + 2f
    1f - back * back * back / 2f
  }

/**
 * A spring's step response as a function of how much of a fixed [durationMillis] has passed, so a
 * clock-driven progress can overshoot and settle like [spec] without running an animation. The
 * value is exactly 1 at fraction 1, where the spring has settled to within a fraction of a percent.
 */
internal class SpringCurve(
  private val spec: SpringSpec<Float>,
  private val durationMillis: Float,
) {
  fun at(fraction: Float): Float {
    if (fraction <= 0f) return 0f
    if (fraction >= 1f) return 1f
    val seconds = fraction * durationMillis / MillisPerSecond
    val damping = spec.dampingRatio
    val natural = sqrt(spec.stiffness)
    val decay = exp(-damping * natural * seconds)
    return if (damping < 1f) {
      val damped = natural * sqrt(1f - damping * damping)
      val phase = damped * seconds
      1f - decay * (cos(phase) + damping * natural / damped * sin(phase))
    } else {
      1f - (1f + natural * seconds) * decay
    }
  }
}

internal fun degreesToRadians(degrees: Float): Float = degrees * (PI.toFloat() / HalfTurnDegrees)
