package com.pocketvcr.feature.intro.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import com.pocketvcr.ui.ktx.MotionClock
import com.pocketvcr.ui.ktx.loopPhaseAt
import com.pocketvcr.ui.locals.LocalMotionClock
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
 * Whether the card these loops are on is the one the pager has settled on. A card that is not holds
 * its loops at their start, so a card swiped into view begins from the start rather than part-way.
 */
internal val LocalIntroPlaying: ProvidableCompositionLocal<Boolean> = compositionLocalOf { true }

/**
 * The phase of a loop that began at [startedMillis] on this clock: [rest] while the clock is frozen
 * or holds its loops, the start while its card is not [playing], and otherwise the time since it began.
 */
internal fun MotionClock.introLoopPhase(
  startedMillis: Long,
  durationMillis: Int,
  rest: Float,
  playing: Boolean,
): Float =
  when {
    frozen || holdsLoops -> rest
    !playing -> 0f
    else -> loopPhaseAt(nowMillis - startedMillis, durationMillis, LinearEasing)
  }

/**
 * The phase of one of the intro's endless loops, from 0 to 1, on the shared clock. It starts again
 * from 0 each time its card becomes the settled one ([LocalIntroPlaying]) and holds at 0 while the
 * card is not. It holds [rest] with reduced motion and while the clock is frozen, so a still card is
 * drawn the same way every time. Read it in a draw or layer lambda.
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
    rememberPlayingLoop(durationMillis, label, rest)
  }

@Composable
private fun rememberPlayingLoop(
  durationMillis: Int,
  label: String,
  rest: Float,
): State<Float> {
  val clock = LocalMotionClock.current
  val playing = LocalIntroPlaying.current
  val startedMillis = remember(clock, playing) { Snapshot.withoutReadObservation { clock.nowMillis } }
  if (playing) LaunchedEffect(clock) { clock.animateLoop() }
  return remember(clock, durationMillis, label, rest, playing, startedMillis) {
    object : State<Float> {
      override val value: Float
        get() = clock.introLoopPhase(startedMillis, durationMillis, rest, playing)
    }
  }
}
