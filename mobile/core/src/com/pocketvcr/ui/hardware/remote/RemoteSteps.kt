package com.pocketvcr.ui.hardware.remote

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Steps tracking and wear one meter segment per press. A value saved between two positions shows the nearest, and the
 * first press moves it on in the key's direction.
 */
internal object RemoteSteps {
  const val TrackingPositions = 9
  const val WearPositions = 11
  private const val TrackingLowest = -1f
  private const val TrackingSpan = 2f
  private const val Slack = 0.001f

  fun trackingPosition(tracking: Float): Int = position((tracking - TrackingLowest) / TrackingSpan, TrackingPositions)

  fun wearPosition(wear: Float): Int = position(wear, WearPositions)

  fun stepTracking(
    tracking: Float,
    up: Boolean,
  ): Float {
    val share = step((tracking - TrackingLowest) / TrackingSpan, TrackingPositions, up)
    return TrackingLowest + share * TrackingSpan
  }

  fun stepWear(
    wear: Float,
    up: Boolean,
  ): Float = step(wear, WearPositions, up)

  private fun position(
    share: Float,
    positions: Int,
  ): Int = (share * (positions - 1)).roundToInt().coerceIn(0, positions - 1)

  private fun step(
    share: Float,
    positions: Int,
    up: Boolean,
  ): Float {
    val last = positions - 1
    val at = share * last
    val next = if (up) floor(at + Slack).toInt() + 1 else ceil(at - Slack).toInt() - 1
    return next.coerceIn(0, last).toFloat() / last
  }
}
