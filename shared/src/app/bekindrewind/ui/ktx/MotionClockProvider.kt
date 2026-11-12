package app.bekindrewind.ui.ktx

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import app.bekindrewind.ui.locals.LocalMotionClock
import app.bekindrewind.ui.locals.LocalMotionFrozen
import kotlin.time.Duration

@Stable
private class RunningMotionClock(
  private val loopsHeld: Boolean,
) : MotionClock {
  private val demand = FrameDemand(loopsHeld) { withFrameMillis { it } }

  override val nowMillis: Long
    get() = demand.nowMillis

  override val frozen: Boolean = loopsHeld
  override val holdsLoops: Boolean = loopsHeld

  override suspend fun animateLoop() = demand.loop()

  override suspend fun animateSequence(
    startMillis: Long,
    length: Duration,
  ) = demand.sequence(startMillis, length)

  suspend fun run() = demand.run()
}

/**
 * Provides the running [MotionClock], which follows the frame clock and so stops when the platform
 * stops drawing the app. It asks for frames only while a loop is on screen or a finite sequence is
 * in flight; with [LocalMotionFrozen] set, loops are held and only sequences ask. This is the only
 * file that may use frame-clock APIs.
 */
@Composable
fun MotionClockProvider(content: @Composable () -> Unit) {
  val loopsHeld = LocalMotionFrozen.current
  val clock = remember(loopsHeld) { RunningMotionClock(loopsHeld) }
  LaunchedEffect(clock) { clock.run() }
  CompositionLocalProvider(LocalMotionClock provides clock, content = content)
}
