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
import com.pocketvcr.designsystem.motion.LocalMotionClock
import com.pocketvcr.designsystem.motion.LocalReducedMotion
import com.pocketvcr.designsystem.motion.MotionClock
import com.pocketvcr.designsystem.motion.loopPhaseAt
import com.pocketvcr.designsystem.motion.skipMotion
import kotlinx.coroutines.delay

internal fun arrivalPending(
  active: Boolean,
  value: Float,
): Boolean = active && value < 1f

/**
 * Runs from 0 to 1 once while [active] is true, resuming where a cancel left it, and is 1 from the start
 * when motion is reduced or frozen. Read it in a draw or layer lambda.
 */
@Composable
internal fun rememberArrival(
  active: Boolean,
  spec: AnimationSpec<Float>,
  delayMillis: Int = 0,
): Animatable<Float, *> {
  val skip = skipMotion()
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
 * A card that is not settled holds its loops at their start, so a card swiped into view begins from the start.
 */
internal val LocalIntroPlaying: ProvidableCompositionLocal<Boolean> = compositionLocalOf { true }

/**
 * Gives the phase of a loop that began at [startedMillis]: [rest] while the clock is frozen or holds its
 * loops, the start while its card is not [playing], and otherwise the time since it began.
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
 * Gives the phase of an endless intro loop, from 0 to 1, restarting each time its card settles
 * ([LocalIntroPlaying]) and holding at 0 while it is not. It holds [rest] with reduced motion and while
 * the clock is frozen, so a still card draws the same every time. Read it in a draw or layer lambda.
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
