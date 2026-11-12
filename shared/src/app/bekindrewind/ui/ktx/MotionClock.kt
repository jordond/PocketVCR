package app.bekindrewind.ui.ktx

import androidx.compose.animation.core.Easing
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import kotlin.time.Duration

/**
 * The one clock every endless animation and every deck-driven sequence reads. [nowMillis] is
 * snapshot state, so reading it in the draw or layout phase invalidates only drawing.
 */
@Stable
interface MotionClock {
  val nowMillis: Long

  /** True when the time is held or loops are, so one-shot decorations may snap to rest. */
  val frozen: Boolean

  /** True when endless loops hold their frozen phase instead of following [nowMillis]. */
  val holdsLoops: Boolean

  /** Suspends while an endless loop is on screen, so the clock keeps advancing for it. */
  suspend fun animateLoop() {}

  /**
   * Suspends until a sequence of [length] that began at [startMillis] has reached its end, so the
   * clock keeps advancing for it even when loops are held.
   */
  suspend fun animateSequence(
    startMillis: Long,
    length: Duration,
  ) {}
}

/** A clock that holds whatever time a test or the kit gallery sets. */
@Stable
class FrozenMotionClock(
  initialMillis: Long = 0L,
) : MotionClock {
  override var nowMillis: Long by mutableLongStateOf(initialMillis)

  override val frozen: Boolean = true

  override val holdsLoops: Boolean = false
}

/** The position within a cycle of [durationMillis] at [nowMillis], from 0 to 1, shaped by [easing]. */
fun loopPhaseAt(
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
 * The phase of an endless loop on this clock: [frozenPhase] when it was passed and the clock is
 * frozen, zero when loops are held without one, and otherwise a function of [nowMillis].
 */
fun MotionClock.loopPhase(
  durationMillis: Int,
  easing: Easing,
  frozenPhase: Float?,
): Float =
  when {
    frozenPhase != null && (frozen || holdsLoops) -> frozenPhase
    holdsLoops -> 0f
    else -> loopPhaseAt(nowMillis, durationMillis, easing)
  }

/** How far a sequence of [length] that began at [startMillis] has got, clamped to 0..1. */
fun MotionClock.progressSince(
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
