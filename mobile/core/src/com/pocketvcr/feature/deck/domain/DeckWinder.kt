package com.pocketvcr.feature.deck.domain

import com.pocketvcr.core.domain.deck.DeckEvent
import com.pocketvcr.core.domain.deck.DeckState
import com.pocketvcr.core.domain.deck.DeckTimings
import com.pocketvcr.core.domain.deck.Direction
import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.core.platform.media.TapePlayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.abs
import kotlin.time.Duration
import kotlin.time.TimeSource

/** What the deck does when a wind that it began by itself reaches the end of its run. */
internal enum class AfterWind {
  Rest,
  Play,

  /** The rewind is the one the deck does by itself at the end of the tape. */
  AutoRewind,
}

/** Full-speed winding, and the run back to the start that comes before an eject. */
internal class DeckWinder(
  private val player: TapePlayer,
  private val state: MutableStateFlow<DeckState>,
  private val timeSource: TimeSource.WithComparableMarks,
  private val timings: DeckTimings,
  private val become: (Transport, Int?) -> Unit,
  private val emit: (DeckEvent) -> Unit,
) {
  private var wind: Wind? = null

  var after = AfterWind.Rest

  val winding: Boolean
    get() = wind != null

  /** Winds towards an end of the tape. False when it is already there, and nothing winds. */
  fun start(
    direction: Direction,
    then: AfterWind = AfterWind.Rest,
  ): Boolean {
    after = AfterWind.Rest
    val current = state.value
    val target = if (direction == Direction.Forward) current.duration else Duration.ZERO
    if (current.counter == target) {
      emit(if (direction == Direction.Forward) DeckEvent.TapeEnd else DeckEvent.TapeStart)
      return false
    }
    val share = abs((target - current.counter) / current.duration)
    wind =
      Wind(
        from = current.counter,
        to = target,
        travel = (timings.fullWind * share).coerceAtLeast(timings.windTick),
        started = timeSource.markNow(),
      )
    after = then
    become(if (direction == Direction.Forward) Transport.FastForward else Transport.Rewind, null)
    emit(DeckEvent.WindStarted(direction))
    return true
  }

  /** The wind runs on, and a play that was waiting on it is dropped. */
  fun rest() {
    if (after == AfterWind.Play) after = AfterWind.Rest
  }

  val indexing: Boolean
    get() = wind?.index != null

  /** The video an index wind is winding to, counting from 0, or null when none is. */
  val indexTarget: Int?
    get() = wind?.index

  /**
   * Winds to the mark of video [part], from where the tape is, as the full-speed wind sounds. A wind
   * that is running is retargeted from where it is. Its end has [DeckEvent.Index] in place of the tape-end events.
   */
  fun startIndex(
    part: Int,
    then: AfterWind,
  ) {
    val current = state.value
    val target = current.marks[part]
    val share = if (current.duration > Duration.ZERO) abs((target - current.counter) / current.duration) else 0.0
    wind =
      Wind(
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
      emit(DeckEvent.WindStarted(if (winding == Transport.FastForward) Direction.Forward else Direction.Backward))
    }
  }

  /** Moves the counter along the wind. True once the wind has run its course. */
  fun advance(): Boolean {
    val winding = wind ?: return false
    if (winding.finished) return true
    state.update { it.copy(counter = winding.position()) }
    return false
  }

  /**
   * No video is decoded while winding, so the player is moved once, to where the tape stopped.
   * Returns whether play follows, and null when nothing was winding.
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

  /** The tape is run back to the start before it comes out, so that no rewind has to be asked for. */
  suspend fun rewindForEject() {
    val current = state.value
    if (current.counter <= Duration.ZERO || current.duration <= Duration.ZERO) return
    val share = current.counter / current.duration
    val winding =
      Wind(
        from = current.counter,
        to = Duration.ZERO,
        travel = minOf(timings.fullWind * share, timings.ejectRewind).coerceAtLeast(timings.windTick),
        started = timeSource.markNow(),
      )
    become(Transport.Rewind, null)
    emit(DeckEvent.WindStarted(Direction.Backward))
    while (!winding.finished) {
      delay(timings.windTick)
      state.update { it.copy(counter = winding.position()) }
    }
    player.seekTo(Duration.ZERO)
    state.update { it.copy(counter = Duration.ZERO) }
    emit(DeckEvent.WindEnded)
  }
}
