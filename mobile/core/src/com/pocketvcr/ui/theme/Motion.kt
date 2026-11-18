package com.pocketvcr.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring

object Motion {
  const val Fast: Int = 90
  const val Base: Int = 200
  const val Slow: Int = 400
  const val SpinLoop: Int = 800
  const val StripeLoop: Int = 700
  const val PushLoop: Int = 600
  const val BlinkLoop: Int = 1000

  /** A pushed screen sliding in from the end edge, and back out on a pop. */
  const val ScreenSlide: Int = 300

  /** A screen that comes up from the bottom edge. */
  const val ScreenRise: Int = 420

  /** A screen that came up going back down. Shorter than [ScreenRise], as a leaving thing is. */
  const val ScreenFall: Int = 360

  val EaseOut: Easing = CubicBezierEasing(0.2f, 0.7f, 0.2f, 1f)
  val EaseIn: Easing = CubicBezierEasing(0.6f, 0f, 0.9f, 0.4f)

  /** Two screens moving together, one arriving and one leaving. */
  val Standard: Easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

  /** The scale a mark or sticker springs up from when it arrives with [Pop]. */
  const val PopFrom: Float = 0.5f

  val Pop: SpringSpec<Float> = spring(dampingRatio = 0.55f, stiffness = 400f)
  val Clunk: SpringSpec<Float> = spring(dampingRatio = 0.8f, stiffness = 900f)
}
