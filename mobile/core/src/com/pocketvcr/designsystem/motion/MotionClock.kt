package com.pocketvcr.designsystem.motion

import androidx.compose.animation.core.Easing
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import kotlin.time.Duration

/**
 * Read [nowMillis] in the draw or layout phase: it is snapshot state, so a read there invalidates only drawing. The
 * clock advances only while [animateLoop] or [animateSequence] is suspended, and a sequence asks even when loops are
 * held. When [frozen], one-shot decorations may snap to rest.
 */
@Stable
internal interface MotionClock {
  val nowMillis: Long

  /**
   * True when the time or the loops are held.
   */
  val frozen: Boolean

  /**
   * True when endless loops keep their frozen phase instead of following [nowMillis].
   */
  val holdsLoops: Boolean

  suspend fun animateLoop() {}

  suspend fun animateSequence(
    startMillis: Long,
    length: Duration,
  ) {}
}

@Stable
internal class FrozenMotionClock(
  initialMillis: Long = 0L,
) : MotionClock {
  override var nowMillis: Long by mutableLongStateOf(initialMillis)

  override val frozen: Boolean = true

  override val holdsLoops: Boolean = false
}

internal fun loopPhaseAt(
  nowMillis: Long,
  durationMillis: Int,
  easing: Easing,
): Float {
  if (durationMillis <= 0) return 0f
  val cycle = durationMillis.toLong()
  val position = ((nowMillis % cycle) + cycle) % cycle
  return easing.transform(position.toFloat() / durationMillis)
}

/**
 * Gives [frozenPhase] when it was passed and the clock is frozen, zero when loops are held without
 * one, and otherwise the phase at [MotionClock.nowMillis].
 */
internal fun MotionClock.loopPhase(
  durationMillis: Int,
  easing: Easing,
  frozenPhase: Float?,
): Float =
  when {
    frozenPhase != null && (frozen || holdsLoops) -> frozenPhase
    holdsLoops -> 0f
    else -> loopPhaseAt(nowMillis, durationMillis, easing)
  }

internal fun MotionClock.progressSince(
  startMillis: Long,
  length: Duration,
): Float {
  val lengthMillis = length.inWholeMilliseconds
  val elapsed = nowMillis - startMillis
  return when {
    elapsed <= 0L -> 0f
    lengthMillis <= 0L || elapsed >= lengthMillis -> 1f
    else -> elapsed.toFloat() / lengthMillis
  }
}
