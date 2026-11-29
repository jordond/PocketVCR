package com.pocketvcr.core.model.deck

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.tape.FrameGrid
import kotlin.time.Duration

internal enum class Transport {
  Empty,
  Loading,
  Stopped,
  Playing,
  Paused,
  Cue,
  Review,
  FastForward,
  Rewind,
  Ejecting,
  ;

  /**
   * Excludes the empty slot and a tape still loading. Stays true while the tape ejects.
   */
  val loaded: Boolean
    get() = this != Empty && this != Loading

  val searching: Boolean
    get() = this == Cue || this == Review

  val winding: Boolean
    get() = this == FastForward || this == Rewind

  /**
   * False shows the blue screen.
   */
  val showsPicture: Boolean
    get() = this == Playing || this == Paused || searching
}

internal enum class MechanismStep {
  Seating,
  Threading,
  Unthreading,
  Unseating,
}

internal enum class ServoSettle {
  // The servo re-locks on the way into or out of picture search.
  Search,
  LockIn,
}

@Immutable
internal data class DeckPhase(
  val step: MechanismStep,
  val length: Duration,
)

// A player may report a position a tick under a mark it has just sought to.
private val MarkTolerance = FrameGrid.Frame / 2

internal fun List<Duration>.videoUnder(position: Duration): Int =
  indexOfLast { it <= position + MarkTolerance }.coerceAtLeast(0)

@Immutable
internal data class DeckState(
  val transport: Transport = Transport.Empty,
  val counter: Duration = Duration.ZERO,
  val duration: Duration = Duration.ZERO,
  // Signed, and null outside picture search.
  val searchRate: Float? = null,
  // Null when the servo is not re-locking. A settle scrambles the picture.
  val settle: ServoSettle? = null,
  val settleLength: Duration = Duration.ZERO,
  // Held while the deck is busy with a transition.
  val pending: DeckButton? = null,
  // Null outside loading and ejecting.
  val phase: DeckPhase? = null,
  val marks: List<Duration> = emptyList(),
  // Index of the video the index wind is winding to, from 0, or null when no index wind is running.
  val indexTarget: Int? = null,
) {
  val part: Int
    get() = marks.videoUnder(counter)

  val settling: Boolean
    get() = settle != null

  /**
   * Runs from 0 to 1, and the reels follow it.
   */
  val played: Float
    get() = if (duration > Duration.ZERO) (counter / duration).toFloat().coerceIn(0f, 1f) else 0f
}
