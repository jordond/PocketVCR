package com.pocketvcr.core.domain.deck.transport

import com.pocketvcr.core.model.deck.DeckDirection
import com.pocketvcr.core.model.deck.DeckEvent
import com.pocketvcr.core.model.deck.DeckState
import com.pocketvcr.core.model.deck.DeckTimings
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.core.platform.media.TapePlayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.abs
import kotlin.time.Duration
import kotlin.time.TimeSource

/**
 * Action the deck takes when a wind it started itself reaches the end of its run.
 */
internal enum class AfterWind {
  Rest,
  Play,

  AutoRewind,
}

internal class DeckWinder(
  private val player: TapePlayer,
  private val state: MutableStateFlow<DeckState>,
  private val timeSource: TimeSource.WithComparableMarks,
  private val timings: DeckTimings,
  private val become: (Transport, Int?) -> Unit,
  private val emit: (DeckEvent) -> Unit,
) {
  private var wind: WindTravel? = null

  var after = AfterWind.Rest

  val winding: Boolean
    get() = wind != null

  /**
   * False when the tape is already at that end, and nothing winds.
   */
  fun start(
    direction: DeckDirection,
    then: AfterWind = AfterWind.Rest,
  ): Boolean {
    after = AfterWind.Rest
    val current = state.value
    val target = if (direction == DeckDirection.Forward) current.duration else Duration.ZERO
    if (current.counter == target) {
      emit(if (direction == DeckDirection.Forward) DeckEvent.TapeEnd else DeckEvent.TapeStart)
      return false
    }
    val share = abs((target - current.counter) / current.duration)
    wind =
      WindTravel(
        from = current.counter,
        to = target,
        travel = (timings.fullWind * share).coerceAtLeast(timings.windTick),
        started = timeSource.markNow(),
      )
    after = then
    become(if (direction == DeckDirection.Forward) Transport.FastForward else Transport.Rewind, null)
    emit(DeckEvent.WindStarted(direction))
    return true
  }

  /**
   * The wind runs on, and a play that was waiting on it is dropped.
   */
  fun rest() {
    if (after == AfterWind.Play) after = AfterWind.Rest
  }

  val indexing: Boolean
    get() = wind?.index != null

  /**
   * Counts from 0.
   */
  val indexTarget: Int?
    get() = wind?.index

  /**
   * Winds to the mark of video [part] from where the tape is, as the full-speed wind sounds. A running wind is
   * retargeted from where it is. Its end has [DeckEvent.Index] in place of the tape-end events.
   */
  fun startIndex(
    part: Int,
    then: AfterWind,
  ) {
    val current = state.value
    val target = current.marks[part]
    val share = if (current.duration > Duration.ZERO) abs((target - current.counter) / current.duration) else 0.0
    wind =
      WindTravel(
        from = current.counter,
        to = target,
        travel = (timings.fullWind * share).coerceAtLeast(timings.indexWindMinimum),
        started = timeSource.markNow(),
        index = part,
      )
    after = then
    val winding = if (target >= current.counter) Transport.FastForward else Transport.Rewind
    become(winding, part)
    if (current.transport != winding) {
      val direction = if (winding == Transport.FastForward) DeckDirection.Forward else DeckDirection.Backward
      emit(DeckEvent.WindStarted(direction))
    }
  }

  /**
   * True once the wind has run its course.
   */
  fun advance(): Boolean {
    val winding = wind ?: return false
    if (winding.finished) return true
    state.update { it.copy(counter = winding.position()) }
    return false
  }

  /**
   * Moves the player once, to where the tape stopped, since no video is decoded while winding. Returns whether play
   * follows, and null when nothing was winding.
   */
  suspend fun end(reachedEdge: Boolean): Boolean? {
    val winding = wind ?: return null
    val position = if (reachedEdge) winding.to else winding.position()
    val marked = winding.index
    val playing = after == AfterWind.Play && reachedEdge
    wind = null
    after = AfterWind.Rest
    player.seekTo(position)
    become(Transport.Stopped, null)
    state.update { it.copy(counter = position) }
    emit(DeckEvent.WindEnded)
    if (reachedEdge) {
      emit(
        when {
          marked != null -> DeckEvent.Index(marked, thenPlay = playing)
          position == Duration.ZERO -> DeckEvent.TapeStart
          else -> DeckEvent.TapeEnd
        },
      )
    }
    return playing
  }

  /**
   * Runs the tape back to the start before it comes out, so no rewind has to be asked for.
   */
  suspend fun rewindForEject() {
    val current = state.value
    if (current.counter <= Duration.ZERO || current.duration <= Duration.ZERO) return
    val share = current.counter / current.duration
    val winding =
      WindTravel(
        from = current.counter,
        to = Duration.ZERO,
        travel = minOf(timings.fullWind * share, timings.ejectRewind).coerceAtLeast(timings.windTick),
        started = timeSource.markNow(),
      )
    become(Transport.Rewind, null)
    emit(DeckEvent.WindStarted(DeckDirection.Backward))
    while (!winding.finished) {
      delay(timings.windTick)
      state.update { it.copy(counter = winding.position()) }
    }
    player.seekTo(Duration.ZERO)
    state.update { it.copy(counter = Duration.ZERO) }
    emit(DeckEvent.WindEnded)
  }
}
