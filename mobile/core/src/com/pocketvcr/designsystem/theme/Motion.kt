package com.pocketvcr.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring

internal object Motion {
  const val Fast: Int = 90
  const val Base: Int = 200
  const val Slow: Int = 400
  const val SpinLoop: Int = 800
  const val StripeLoop: Int = 700
  const val PushLoop: Int = 600
  const val BlinkLoop: Int = 1000
  const val ClockHold: Int = 900

  const val ScreenSlide: Int = 300
  const val ScreenRise: Int = 420
  const val ScreenFall: Int = 360

  val EaseOut: Easing = CubicBezierEasing(0.2f, 0.7f, 0.2f, 1f)
  val EaseIn: Easing = CubicBezierEasing(0.6f, 0f, 0.9f, 0.4f)

  /**
   * For two screens moving together, one arriving and one leaving.
   */
  val Standard: Easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

  const val PopFrom: Float = 0.5f

  val Pop: SpringSpec<Float> = spring(dampingRatio = 0.55f, stiffness = 400f)
  val Clunk: SpringSpec<Float> = spring(dampingRatio = 0.8f, stiffness = 900f)
}
