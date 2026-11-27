package com.pocketvcr.core.domain.deck

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.tape.FrameGrid
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PartToPlay
import com.pocketvcr.core.domain.tape.TapePart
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

  /** Whether a tape is seated in the deck: not the empty slot and not while it loads. It stays so while the tape ejects. */
  val loaded: Boolean
    get() = this != Empty && this != Loading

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

  /** Wind to the next index mark and play. */
  IndexForward,

  /** Wind to the start of this video, or to the previous one when near its start. */
  IndexBack,
}

/** A step of the mechanism while a cassette goes in or comes out. */
enum class MechanismStep {
  /** The cassette is lowered into the well and the lid shuts. */
  Seating,

  /** The tape is wrapped round the drum and the television comes up. */
  Threading,

  Unthreading,
  Unseating,
}

enum class Settle {
  /** The servo re-locks on the way into or out of picture search. */
  Search,

  /** The servo locks onto the tape as play starts. */
  LockIn,
}

/** The mechanism step the deck is in and how long it lasts, so progress is elapsed over [length]. */
@Immutable
data class DeckPhase(
  val step: MechanismStep,
  val length: Duration,
)

/** A player may report a position a tick under a mark it has just sought to, so half a frame counts as on it. */
private val MarkTolerance = FrameGrid.Frame / 2

/** Which of the videos that start at these index marks is under [position], counting from 0. */
internal fun List<Duration>.videoUnder(position: Duration): Int =
  indexOfLast { it <= position + MarkTolerance }.coerceAtLeast(0)

@Immutable
data class DeckState(
  val transport: Transport = Transport.Empty,
  /** The tape position. It shows the video's own time, also while winding. */
  val counter: Duration = Duration.ZERO,
  val duration: Duration = Duration.ZERO,
  /** The signed picture search speed, or null outside picture search. */
  val searchRate: Float? = null,
  /** What the servo is re-locking after, which scrambles the picture, or null when it is not. */
  val settle: Settle? = null,
  /** How long the current [settle] lasts, so the picture's motion takes its length from the deck. */
  val settleLength: Duration = Duration.ZERO,
  /** The button the deck has not acted on yet, because it is busy with a transition. */
  val pending: DeckButton? = null,
  /** The step of loading or ejecting, or null at any other time. */
  val phase: DeckPhase? = null,
  /** The counter reading where each video starts: the index marks. Empty with no tape in. */
  val marks: List<Duration> = emptyList(),
  /** The index wind's target, the number of the video it winds to counting from 0, or null outside one. */
  val indexTarget: Int? = null,
) {
  /** The video under the counter, counting from 0. */
  val part: Int
    get() = marks.videoUnder(counter)

  val settling: Boolean
    get() = settle != null

  /** How much of the tape has been played, from 0 to 1. The reels follow this. */
  val played: Float
    get() = if (duration > Duration.ZERO) (counter / duration).toFloat().coerceIn(0f, 1f) else 0f
}

/** A mechanical moment. Sound and haptics follow these and not button presses. */
@Immutable
sealed interface DeckEvent {
  data object Inserted : DeckEvent

  /** The cassette has dropped into the well. The lid has yet to shut. */
  data object Landed : DeckEvent

  /** The cassette is in and the lid is shut. Threading begins. */
  data object Seated : DeckEvent

  data object Threaded : DeckEvent

  data object PlayEngaged : DeckEvent

  data object Paused : DeckEvent

  data class SearchStarted(
    val direction: Direction,
  ) : DeckEvent

  data object SearchEnded : DeckEvent

  data object Stopped : DeckEvent

  data class WindStarted(
    val direction: Direction,
  ) : DeckEvent

  data object WindEnded : DeckEvent

  /** An index wind has reached the mark of video [part], counting from 0. It takes the place of the tape-end events after [WindEnded]. */
  data class Index(
    val part: Int,
    /** Play follows at once, so the play that comes next is part of this event and not a new one. */
    val thenPlay: Boolean,
  ) : DeckEvent

  /** The tape ran out, in play, search or winding. */
  data object TapeEnd : DeckEvent

  data object TapeStart : DeckEvent

  data object EjectStarted : DeckEvent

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

  /**
   * Loads a tape into an empty deck. [parts] are the videos that play, in order, so the deck numbers
   * them 1 to n and knows nothing of those that are gone. Returns null once it is threaded.
   *
   * The tape goes in at the index mark of video [startAt], counting from 0, before any play begins, so
   * a tape put back at a video never plays the start of the first. Whether it then plays is the
   * setting's, as for any tape; when it does not, the deck stays stopped at the mark. With
   * [holdPlay] it stays stopped whatever the setting, for a player that plays it once the head of the
   * tape has been shown.
   */
  suspend fun insert(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    look: VhsLook,
    startAt: Int = 0,
    holdPlay: Boolean = false,
  ): MediaError?

  fun play()

  /** Pauses play or search. From pause it resumes play. */
  fun pause()

  fun stop()

  /**
   * Leaves nothing running for a screen that is going out of sight: play and picture search pause,
   * and a wind runs on to where it was going and rests there, so a play that was waiting on it does
   * not start unseen. A deck in any other mode is left as it is, and it goes on standing by until a
   * transport button is pressed, a video is asked for with [index], the tape is ejected or
   * [endStandBy] is called: a tape that is loading, or that is loaded meanwhile, stays stopped
   * whatever the setting says. A search key that is let go is no press, since a finger is lifted
   * when the screen goes too. A stand-by that is ended before the deck came to it is not carried out.
   */
  fun standBy()

  /** The screen is in sight again, so a tape that is loading or is loaded from now on plays as the setting says. */
  fun endStandBy()

  /** Picture search in play, one frame forward in pause, full-speed winding from stop. */
  fun fastForward()

  /** Picture search in play, one frame back in pause, full-speed winding from stop. */
  fun rewind()

  /** Runs picture search at its faster speed while [held]. */
  fun holdSearch(held: Boolean)

  /** Leaves picture search for play. */
  fun releaseSearch()

  /** The next index mark, or the start of this video, and a play from there. Dead for a tape of one. */
  fun indexForward()

  fun indexBack()

  /** Winds to the mark of video [to], counting from 0, as a list of the tape's videos asks. */
  fun index(to: Int)

  fun setLook(look: VhsLook)

  /** Moves where the crop of the loaded video [part] is cut from, from 0 to 1. */
  fun setCropAt(
    part: PartId,
    at: Float,
  )

  /**
   * Crops the picture on screen to the tube's [ratio], or to nothing when it is null: the ZOOM key.
   * It is the television's, so it stays from tape to tape, and it never reaches a copy.
   */
  fun setScreenCrop(ratio: PictureRatio?)

  /** Stops if needed, then ejects. Returns once the deck is empty. */
  suspend fun eject()
}
