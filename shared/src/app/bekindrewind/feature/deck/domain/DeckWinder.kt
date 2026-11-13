package app.bekindrewind.feature.deck.domain

import app.bekindrewind.core.domain.deck.DeckEvent
import app.bekindrewind.core.domain.deck.DeckState
import app.bekindrewind.core.domain.deck.DeckTimings
import app.bekindrewind.core.domain.deck.Direction
import app.bekindrewind.core.domain.deck.Transport
import app.bekindrewind.core.platform.media.TapePlayer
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
  private val become: (Transport) -> Unit,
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
    become(if (direction == Direction.Forward) Transport.FastForward else Transport.Rewind)
    emit(DeckEvent.WindStarted(direction))
    return true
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
    val playing = after == AfterWind.Play && reachedEdge
    wind = null
    after = AfterWind.Rest
    player.seekTo(position)
    become(Transport.Stopped)
    state.update { it.copy(counter = position) }
    emit(DeckEvent.WindEnded)
    if (reachedEdge) emit(if (position == Duration.ZERO) DeckEvent.TapeStart else DeckEvent.TapeEnd)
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
    become(Transport.Rewind)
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
