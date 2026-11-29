package com.pocketvcr.feature.trim.ui

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.tape.FrameGrid
import com.pocketvcr.core.model.tape.TapeLimits
import kotlin.time.Duration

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

  val lastFrame: Duration
    get() = (length - FrameGrid.Frame).coerceAtLeast(Duration.ZERO)

  private val latestStart: Duration
    get() = to - TapeLimits.ShortestPart

  private val earliestEnd: Duration
    get() = from + TapeLimits.ShortestPart

  fun reach(tab: TrimTab): ClosedRange<Duration> =
    when (tab) {
      TrimTab.Start -> Duration.ZERO..latestStart
      TrimTab.End -> (earliestEnd - FrameGrid.Frame)..(length - FrameGrid.Frame)
    }

  fun withStart(at: Duration): MovedDraft {
    val snapped = FrameGrid.snap(at).coerceAtLeast(Duration.ZERO)
    val latest = latestStart
    return MovedDraft(copy(from = minOf(snapped, latest)), if (snapped > latest) TabLimit.Minimum else null)
  }

  fun withEnd(at: Duration): MovedDraft {
    val snapped = FrameGrid.snap(at)
    val earliest = earliestEnd
    val stop =
      when {
        snapped < earliest -> TabLimit.Minimum
        snapped >= length -> TabLimit.VideoEnd
        else -> null
      }
    return MovedDraft(copy(to = snapped.coerceIn(earliest, length)), stop)
  }

  /**
   * A tab moved to the frame at [at]: the start frame is the first one kept and the end frame, which
   * is the one on screen when `OUT` is pressed, is the last one kept. The stored end stays exclusive,
   * so it is a frame past [at].
   */
  fun moved(
    tab: TrimTab,
    at: Duration,
  ): MovedDraft =
    when (tab) {
      TrimTab.Start -> withStart(at)
      TrimTab.End -> withEnd(at + FrameGrid.Frame)
    }

  fun at(tab: TrimTab): Duration =
    when (tab) {
      TrimTab.Start -> from
      TrimTab.End -> to - FrameGrid.Frame
    }

  companion object {
    fun whole(length: Duration) = TrimDraft(Duration.ZERO, length, length)

    /**
     * Missing ends are the video's own, and the draft is kept inside [length].
     */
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
