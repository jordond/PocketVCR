package com.pocketvcr.feature.deck.domain

import com.pocketvcr.core.domain.deck.DeckState
import com.pocketvcr.core.domain.deck.Direction
import com.pocketvcr.core.domain.deck.Settle
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.tape.PartToPlay
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.platform.media.TapePlayerEvent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.TimeSource

internal val Direction.sign: Float
  get() = if (this == Direction.Forward) 1f else -1f

internal sealed interface Input {
  class Do(
    val commands: List<Command>,
  ) : Input

  class Player(
    val event: TapePlayerEvent,
  ) : Input

  data object Tick : Input
}

internal sealed interface Command {
  /** A transport button, of which only the last pressed during a transition is acted on. */
  val isButton: Boolean
    get() = true

  /** A change to a search that is running, which follows the button that began it. */
  val modifiesSearch: Boolean
    get() = false

  class Insert(
    val parts: List<PartToPlay>,
    val frame: PictureRatio,
    val look: VhsLook,
    val startAt: Int,
    val done: CompletableDeferred<MediaError?>,
    /** The deck stays stopped once it is threaded, whatever the setting. */
    val holdPlay: Boolean = false,
  ) : Command {
    override val isButton = false
  }

  /** An index wind: to the next mark or back by a key, or to the mark of a video by a list. */
  class Index(
    val request: IndexRequest,
  ) : Command

  data object Play : Command

  data object Pause : Command

  data object Stop : Command

  /** It wins over a button pressed before it, as a button does, so a play that was pressed is not carried out unseen. */
  data object StandBy : Command

  class Shuttle(
    val direction: Direction,
  ) : Command

  class HoldSearch(
    val held: Boolean,
  ) : Command {
    override val isButton = false
    override val modifiesSearch = true
  }

  data object ReleaseSearch : Command {
    override val isButton = false
    override val modifiesSearch = true
  }

  class Eject(
    val done: CompletableDeferred<Unit>,
  ) : Command {
    val alsoDone = mutableListOf<CompletableDeferred<Unit>>()
  }
}

internal sealed interface IndexRequest {
  data object Forward : IndexRequest

  data object Back : IndexRequest

  class To(
    val part: Int,
  ) : IndexRequest
}

/**
 * Full-speed winding as a position over time: the tape speeds up, runs and slows down before it
 * stops.
 */
internal class Wind(
  val from: Duration,
  val to: Duration,
  private val travel: Duration,
  private val started: ComparableTimeMark,
  /** The video, counting from 0, whose mark an index wind winds to, or null for a wind to an end of the tape. */
  val index: Int? = null,
) {
  val finished: Boolean
    get() = started.elapsedNow() >= travel

  fun position(): Duration {
    val progress = (started.elapsedNow() / travel).coerceIn(0.0, 1.0)
    val eased = progress * progress * (3 - 2 * progress)
    return from + (to - from) * eased
  }
}

/**
 * Of the buttons pressed during a transition the last one wins (vcr-spec rule 8), except that
 * eject is always carried out (rule 7). A hold or a release of the search that came after that
 * button belongs to it and is carried out after it: a button held down sends its press and its
 * hold together, and the hold must not be lost while the press settles.
 */
internal fun List<Command>.lastWins(): List<Command> {
  val chosen =
    lastOrNull { it is Command.Eject }
      ?: lastOrNull { it.isButton }
      ?: return this
  filter { it !== chosen }.forEach { dropped ->
    when (dropped) {
      is Command.Insert -> dropped.done.complete(MediaError.Busy)
      is Command.Eject -> (chosen as Command.Eject).alsoDone += dropped.done
      else -> Unit
    }
  }
  if (chosen is Command.Eject) return listOf(chosen)
  return listOf(chosen) + drop(indexOf(chosen) + 1).filter { it.modifiesSearch }
}

/**
 * The servo re-locking after play starts or picture search changes. A settle that does not hold the
 * deck is timed by the run loop, which asks when the next one is due.
 */
internal class DeckSettle(
  private val state: MutableStateFlow<DeckState>,
  private val timeSource: TimeSource.WithComparableMarks,
) {
  private var until: ComparableTimeMark? = null

  fun untilDue(): Duration? = until?.let { (-it.elapsedNow()).coerceAtLeast(Duration.ZERO) }

  fun begin(
    kind: Settle,
    length: Duration,
  ) {
    until = timeSource.markNow() + length
    state.update { it.copy(settle = kind, settleLength = length) }
  }

  fun endIfDue() {
    if (until?.let { it.elapsedNow() >= Duration.ZERO } == true) end()
  }

  /** The settle holds the deck for its whole [length]. */
  suspend fun hold(
    kind: Settle,
    length: Duration,
  ) {
    until = null
    state.update { it.copy(settle = kind, settleLength = length) }
    try {
      delay(length)
    } finally {
      end()
    }
  }

  fun end() {
    until = null
    state.update { it.copy(settle = null, settleLength = Duration.ZERO) }
  }

  /** The transport changed, which takes the settle with it. */
  fun forget() {
    until = null
  }
}
