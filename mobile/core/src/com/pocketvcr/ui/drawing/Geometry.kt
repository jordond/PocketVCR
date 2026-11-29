package com.pocketvcr.ui.drawing

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val HalfTurnDegrees = 180f

internal fun degreesToRadians(degrees: Float): Float = degrees * (PI.toFloat() / HalfTurnDegrees)

/**
 * Gives a shadow falling [distance] pixels right and down on the screen in the coordinates of something turned by
 * [degrees], so the shadow keeps falling the same way as it turns.
 */
internal fun turnedShadowOffset(
  distance: Float,
  degrees: Float,
): Offset {
  if (degrees == 0f) return Offset(distance, distance)
  val back = degreesToRadians(-degrees)
  return Offset(distance * (cos(back) - sin(back)), distance * (sin(back) + cos(back)))
}

internal fun centeredRect(
  center: Offset,
  width: Float,
  height: Float,
): Rect = Rect(center - Offset(width / 2f, height / 2f), Size(width, height))
