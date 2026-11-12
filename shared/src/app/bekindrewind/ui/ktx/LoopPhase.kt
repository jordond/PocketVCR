package app.bekindrewind.ui.ktx

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import app.bekindrewind.ui.locals.LocalMotionClock
import kotlin.time.Duration

/**
 * The position within an endless cycle, from 0 to 1, taken from the [MotionClock]. Read the
 * value in the draw or layout phase. With loops held (an automation run) it stays at
 * [frozenPhase], and a fixed clock gives the same function of its time unless [frozenPhase] is
 * passed, which then wins.
 */
@Composable
fun rememberLoopPhase(
  durationMillis: Int,
  label: String,
  easing: Easing = LinearEasing,
  frozenPhase: Float? = null,
): State<Float> {
  val clock = LocalMotionClock.current
  LaunchedEffect(clock) { clock.animateLoop() }
  return remember(clock, durationMillis, easing, frozenPhase, label) {
    object : State<Float> {
      override val value: Float
        get() = clock.loopPhase(durationMillis, easing, frozenPhase)
    }
  }
}

/**
 * Progress from 0 to 1 over [length], restarting from 0 whenever [key] changes. [elapsedAtStart]
 * is how far the sequence had already run when [key] was first seen here, for a screen that is
 * recreated while the deck carries on. Call the result in the draw or layout phase.
 */
@Composable
fun rememberPhaseProgress(
  key: Any?,
  length: Duration,
  elapsedAtStart: Duration = Duration.ZERO,
): () -> Float {
  val clock = LocalMotionClock.current
  val startMillis =
    remember(clock, key) { Snapshot.withoutReadObservation { clock.nowMillis } - elapsedAtStart.inWholeMilliseconds }
  LaunchedEffect(clock, startMillis, length) { clock.animateSequence(startMillis, length) }
  return remember(clock, startMillis, length) { { clock.progressSince(startMillis, length) } }
}
