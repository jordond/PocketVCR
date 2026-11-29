package com.pocketvcr.designsystem.motion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import kotlin.time.Duration

@Stable
private class RunningMotionClock(
  private val loopsHeld: Boolean,
) : MotionClock {
  // Keep every frame-clock API in this file.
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

@Composable
internal fun MotionClockProvider(content: @Composable () -> Unit) {
  val loopsHeld = LocalMotionFrozen.current
  val clock = remember(loopsHeld) { RunningMotionClock(loopsHeld) }
  LaunchedEffect(clock) { clock.run() }
  CompositionLocalProvider(LocalMotionClock provides clock, content = content)
}
