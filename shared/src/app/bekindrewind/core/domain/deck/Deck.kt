package app.bekindrewind.core.domain.deck

import androidx.compose.runtime.Immutable
import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.media.MediaError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlin.time.Duration

enum class Transport {
  Empty,
  Loading,
  Stopped,
  Playing,
  Paused,

  /** Picture search forwards. */
  Cue,

  /** Picture search backwards. */
  Review,

  /** Full-speed winding from stop, with no picture. */
  FastForward,
  Rewind,
  Ejecting,
  ;

  val searching: Boolean
    get() = this == Cue || this == Review

  val winding: Boolean
    get() = this == FastForward || this == Rewind

  /** Whether the television shows the tape and not the blue screen. */
  val showsPicture: Boolean
    get() = this == Playing || this == Paused || searching
}

enum class Direction {
  Forward,
  Backward,
}

enum class DeckButton {
  Play,
  Pause,
  Stop,
  FastForward,
  Rewind,
  Eject,
}

@Immutable
data class DeckState(
  val transport: Transport = Transport.Empty,
  /** The tape position. It shows the video's own time, also while winding. */
  val counter: Duration = Duration.ZERO,
  val duration: Duration = Duration.ZERO,
  /** The signed picture search speed, or null outside picture search. */
  val searchRate: Float? = null,
  /** The servo is re-locking on the way into or out of picture search, and the picture is scrambled. */
  val settling: Boolean = false,
  /** The button the deck has not acted on yet, because it is busy with a transition. */
  val pending: DeckButton? = null,
) {
  /** How much of the tape has been played, from 0 to 1. The reels follow this. */
  val played: Float
    get() = if (duration > Duration.ZERO) (counter / duration).toFloat().coerceIn(0f, 1f) else 0f
}

/** A mechanical moment. Sound and haptics follow these and not button presses. */
@Immutable
sealed interface DeckEvent {
  data object Inserted : DeckEvent

  data object Threaded : DeckEvent

  data object PlayEngaged : DeckEvent

  data object Paused : DeckEvent

  data object FrameStepped : DeckEvent

  data class SearchStarted(
    val direction: Direction,
  ) : DeckEvent

  data object SearchEnded : DeckEvent

  data object Stopped : DeckEvent

  data class WindStarted(
    val direction: Direction,
  ) : DeckEvent

  data object WindEnded : DeckEvent

  /** The tape ran out, in play, search or winding. */
  data object TapeEnd : DeckEvent

  data object TapeStart : DeckEvent

  data object Ejected : DeckEvent

  data class Failed(
    val error: MediaError,
  ) : DeckEvent
}

/**
 * The VCR. It owns the transport state machine of docs/vcr-spec.md.
 *
 * A transition between modes takes time and cannot be interrupted. A button pressed meanwhile is
 * held as [DeckState.pending] and the last one wins, except that eject is never dropped.
 */
interface Deck {
  val state: StateFlow<DeckState>
  val events: Flow<DeckEvent>

  /** Loads a tape into an empty deck. Returns null once it is threaded. */
  suspend fun insert(
    video: VideoRef,
    look: VhsLook,
  ): MediaError?

  fun play()

  /** Pauses play or search. From pause it resumes play. */
  fun pause()

  fun stop()

  /** Picture search in play, one frame forward in pause, full-speed winding from stop. */
  fun fastForward()

  /** Picture search in play, one frame back in pause, full-speed winding from stop. */
  fun rewind()

  /** Runs picture search at its faster speed while [held]. */
  fun holdSearch(held: Boolean)

  /** Leaves picture search for play. */
  fun releaseSearch()

  fun setLook(look: VhsLook)

  /** Stops if needed, then ejects. Returns once the deck is empty. */
  suspend fun eject()
}
