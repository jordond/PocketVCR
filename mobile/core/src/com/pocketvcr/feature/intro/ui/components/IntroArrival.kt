package com.pocketvcr.feature.intro.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import com.pocketvcr.ui.ktx.rememberLoopPhase
import com.pocketvcr.ui.locals.LocalMotionFrozen
import com.pocketvcr.ui.locals.LocalReducedMotion
import kotlinx.coroutines.delay

@Composable
internal fun rememberSkipMotion(): Boolean = LocalReducedMotion.current || LocalMotionFrozen.current

internal fun arrivalPending(
  active: Boolean,
  value: Float,
): Boolean = active && value < 1f

/**
 * A value that goes from 0 to 1 once while [active] is true, resuming if it was cancelled part-way, and is 1 from the start when
 * motion is reduced or frozen. Read it in a draw or layer lambda.
 */
@Composable
internal fun rememberArrival(
  active: Boolean,
  spec: AnimationSpec<Float>,
  delayMillis: Int = 0,
): Animatable<Float, *> {
  val skip = rememberSkipMotion()
  val arrival = remember { Animatable(if (skip) 1f else 0f) }
  LaunchedEffect(active, skip) {
    when {
      skip -> {
        arrival.snapTo(1f)
      }
      arrivalPending(active, arrival.value) -> {
        delay(delayMillis.toLong())
        arrival.animateTo(1f, spec)
      }
    }
  }
  return arrival
}

/**
 * The phase of one of the intro's endless loops, from 0 to 1, on the shared clock. It holds [rest] with reduced motion and while
 * the clock is frozen, so a still card is drawn the same way every time. Read it in a draw or layer lambda.
 */
@Composable
internal fun rememberIntroLoop(
  durationMillis: Int,
  label: String,
  rest: Float = 0f,
): State<Float> =
  if (LocalReducedMotion.current) {
    remember(rest) { mutableFloatStateOf(rest) }
  } else {
    rememberLoopPhase(durationMillis, label, frozenPhase = rest)
  }
