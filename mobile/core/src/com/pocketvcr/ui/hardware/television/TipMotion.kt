package com.pocketvcr.ui.hardware.television

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.runtime.Immutable
import com.pocketvcr.designsystem.theme.Motion
import kotlin.math.floor

/**
 * Turns a set's television between lying wide and standing tall. An [easing] may go past 1, for a set that overshoots
 * and settles.
 */
@Immutable
internal class TipMotion(
  val millis: Int,
  val easing: Easing,
) {
  companion object {
    val Wobble = TipMotion(Motion.Slow, CubicBezierEasing(0.3f, 1.5f, 0.5f, 1f))

    val Topple = TipMotion(millis = 650, easing = CubicBezierEasing(0.7f, 0f, 0.9f, 0.6f))

    val Swivel = TipMotion(Motion.Slow, Motion.EaseOut)

    val Twist = TipMotion(millis = 500, easing = CubicBezierEasing(0.3f, 1.3f, 0.5f, 1f))

    val Ratchet = TipMotion(millis = 640, easing = steppedEasing(steps = 4))
  }
}

// In this file and not beside the sets: the sets are made with these, so neither may wait on the other to load.

internal fun steppedEasing(steps: Int): Easing =
  Easing { fraction ->
    if (fraction >=
      1f
    ) {
      1f
    } else {
      floor(fraction * steps) / steps
    }
  }
