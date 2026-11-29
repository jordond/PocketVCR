package com.pocketvcr.feature.player.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.pocketvcr.designsystem.motion.LocalMotionFrozen
import com.pocketvcr.designsystem.theme.Motion

/**
 * Returns the progress of a wait, for the reel it fills, or null when there is no wait. The wait is reported in
 * steps, so the reel runs on to each one, and goes straight back when a new wait starts from nothing. Call the
 * result while drawing.
 */
@Composable
internal fun rememberTakeoverWound(fraction: Float?): (() -> Float)? {
  val frozen = LocalMotionFrozen.current
  val wound = remember { Animatable(fraction ?: 0f) }
  LaunchedEffect(fraction, frozen) {
    val target = fraction ?: 0f
    if (frozen || target < wound.value) {
      wound.snapTo(target)
    } else {
      wound.animateTo(target, tween(Motion.Base, easing = LinearEasing))
    }
  }
  val read = remember(wound) { { wound.value } }
  return read.takeIf { fraction != null }
}
