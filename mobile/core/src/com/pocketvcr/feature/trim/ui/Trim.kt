package com.pocketvcr.feature.trim.ui

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.deck.DeckTimings
import com.pocketvcr.core.domain.tape.FrameGrid
import com.pocketvcr.core.domain.tape.TapeLimits
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** What the trim screen measures in. */
internal object Trim {
  /** What the bar shows when it is zoomed in. */
  val CloseUp: Duration = 30.seconds

  /** The small pictures along the close-up. */
  const val CloseUpFrames = 8

  /** Tall enough for the bar's track on a dense screen, so the pictures are not drawn larger than they show. */
  const val FramePx = 96

  /** How often the place is read while the picture plays. */
  val Tick: Duration = 100.milliseconds

  /** What a screen reader moves a tab by, for each swipe. */
  val Nudge: Duration = 1.seconds

  /** How far a tap on rewind or fast forward moves the picture while it plays. */
  val Jump: Duration = 5.seconds

  /** The rate of picture search while rewind or fast forward is held: the deck's first rate, not a new number. */
  val SearchRate: Float = DeckTimings().searchRate

  /** The text size from which the screen takes its large-text layout. */
  const val LargeTextScale = 1.5f
}

/** Which of the two tabs. */
internal enum class Tab { Start, End }

/** Why a tab stopped where it did. */
internal enum class Stop {
  /** The part would have been shorter than [TapeLimits.ShortestPart]. */
  Minimum,

  /** The tab is at the end of the video. */
  VideoEnd,
}

/** A draft after a move, and why the tab did not go all the way if it did not. */
internal data class Moved(
  val draft: TrimDraft,
  val stop: Stop? = null,
)

/**
 * The part being chosen: where it starts and where it ends (exclusive), in the video's own time
 * on the frame grid, inside a video that is [length] long. It is never shorter than
 * [TapeLimits.ShortestPart], which needs a video of at least that. An untrimmed end is the
 * video's own, so the draft of a whole video starts at zero and ends at [length].
 */
@Immutable
internal data class TrimDraft(
  val from: Duration,
  val to: Duration,
  val length: Duration,
) {
  val whole: Boolean
    get() = from == Duration.ZERO && to == length

  val part: Duration
    get() = to - from

  /** The frame the picture shows when the video has run out. */
  val lastFrame: Duration
    get() = (length - FrameGrid.Frame).coerceAtLeast(Duration.ZERO)

  /** The latest the start can be, which keeps the part its shortest. */
  private val latestStart: Duration
    get() = to - TapeLimits.ShortestPart

  /** The earliest the end can be, which keeps the part its shortest. */
  private val earliestEnd: Duration
    get() = from + TapeLimits.ShortestPart

  /** Where a tab can be moved to, in the times [at] gives: the stops [withStart] and [withEnd] hold it to. */
  fun reach(tab: Tab): ClosedRange<Duration> =
    when (tab) {
      Tab.Start -> Duration.ZERO..latestStart
      Tab.End -> (earliestEnd - FrameGrid.Frame)..(length - FrameGrid.Frame)
    }

  /** The start moved to [at], and stopped a minimum's length short of the end. */
  fun withStart(at: Duration): Moved {
    val snapped = FrameGrid.snap(at).coerceAtLeast(Duration.ZERO)
    val latest = latestStart
    return Moved(copy(from = minOf(snapped, latest)), if (snapped > latest) Stop.Minimum else null)
  }

  /** The end moved to [at], and stopped a minimum's length after the start or at the video's end. */
  fun withEnd(at: Duration): Moved {
    val snapped = FrameGrid.snap(at)
    val earliest = earliestEnd
    val stop =
      when {
        snapped < earliest -> Stop.Minimum
        snapped >= length -> Stop.VideoEnd
        else -> null
      }
    return Moved(copy(to = snapped.coerceIn(earliest, length)), stop)
  }

  /**
   * A tab moved to the frame at [at]: the start frame is the first one kept and the end frame, which
   * is the one on screen when `OUT` is pressed, is the last one kept. The stored end stays exclusive,
   * so it is a frame past [at].
   */
  fun moved(
    tab: Tab,
    at: Duration,
  ): Moved =
    when (tab) {
      Tab.Start -> withStart(at)
      Tab.End -> withEnd(at + FrameGrid.Frame)
    }

  /** The frame a tab is on: the first frame kept for the start, the last frame kept for the end. */
  fun at(tab: Tab): Duration =
    when (tab) {
      Tab.Start -> from
      Tab.End -> to - FrameGrid.Frame
    }

  companion object {
    fun whole(length: Duration) = TrimDraft(Duration.ZERO, length, length)

    /** The draft of a stored trim, whose missing ends are the video's own, and which is kept inside [length]. */
    fun of(
      from: Duration?,
      to: Duration?,
      length: Duration,
    ): TrimDraft {
      val end = (to ?: length).coerceIn(TapeLimits.ShortestPart, length)
      val start = (from ?: Duration.ZERO).coerceIn(Duration.ZERO, end - TapeLimits.ShortestPart)
      return TrimDraft(start, end, length)
    }
  }
}

/** The 30 seconds the close-up shows, with [place] in the middle where the video is long enough. */
internal fun windowAround(
  place: Duration,
  length: Duration,
): Duration = (place - Trim.CloseUp / 2).coerceIn(Duration.ZERO, (length - Trim.CloseUp).coerceAtLeast(Duration.ZERO))

/** The middle of each of the close-up's equal cells, on the frame grid. */
internal fun frameTimes(start: Duration): List<Duration> =
  List(Trim.CloseUpFrames) { index ->
    FrameGrid.snap(start + Trim.CloseUp * (2 * index + 1) / (2 * Trim.CloseUpFrames))
  }
