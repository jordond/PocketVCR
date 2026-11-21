package com.pocketvcr.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.runtime.Immutable
import com.pocketvcr.ui.theme.Motion
import kotlin.math.floor

/**
 * How a set's television turns between lying wide and standing tall. Every set turns its own way,
 * as each drops the tape its own way. An [easing] may go past 1, which is a set that
 * overshoots and settles.
 */
@Immutable
class TipMotion(
  val millis: Int,
  val easing: Easing,
) {
  companion object {
    /** Tips onto its side, wobbles and settles. */
    val Wobble = TipMotion(Motion.Slow, CubicBezierEasing(0.3f, 1.5f, 0.5f, 1f))

    /** Topples slow and heavy: it speeds up and stops hard. */
    val Topple = TipMotion(millis = 650, easing = CubicBezierEasing(0.7f, 0f, 0.9f, 0.6f))

    /** Swivels on the deck it stands on. */
    val Swivel = TipMotion(Motion.Slow, Motion.EaseOut)

    /** Twists on its hinge, with a little spring. */
    val Twist = TipMotion(millis = 500, easing = CubicBezierEasing(0.3f, 1.3f, 0.5f, 1f))

    /** Ratchets round in the rack, in four clicks. */
    val Ratchet = TipMotion(millis = 640, easing = stepped(steps = 4))
  }
}

// In this file and not beside the sets: the sets are made with these, so neither may wait on the other to load.

/** An easing that holds and jumps on, [steps] times, the last jump landing at the end. */
internal fun stepped(steps: Int): Easing =
  Easing { fraction ->
    if (fraction >=
      1f
    ) {
      1f
    } else {
      floor(fraction * steps) / steps
    }
  }
