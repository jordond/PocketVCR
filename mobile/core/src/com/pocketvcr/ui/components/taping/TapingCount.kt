package com.pocketvcr.ui.components.taping

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.PreparingPart
import com.pocketvcr.core.domain.tape.fraction

/** What the video being made ready is doing, which the card's line says. */
enum class TapingStep { Waiting, Copying, Downloading }

/**
 * How far the taping of several videos has got, across all of them. [position] is the video being
 * made ready ("3 of 5"), [onTape] counts the ready videos on the tape, those it held before
 * included, out of [tapeTotal], and [leftOff] the videos that could not be read.
 */
@Immutable
data class TapingCount(
  val position: Int,
  val of: Int,
  val onTape: Int,
  val tapeTotal: Int,
  val fraction: Float,
  val step: TapingStep,
  val leftOff: Int,
) {
  companion object {
    val Start = TapingCount(1, 1, 0, 1, 0f, TapingStep.Waiting, 0)
  }
}

/**
 * The count before the add is stored, when nothing is known of its copies yet: the first of [total]
 * videos, none of them done, and on the tape only the [held] it had. [tapingCount] counts a video
 * with no entry as ready, which is true only once the add has said which need a copy.
 */
fun tapingStart(
  total: Int,
  held: Int,
): TapingCount {
  val of = total.coerceAtLeast(1)
  return TapingCount(
    position = 1,
    of = of,
    onTape = held,
    tapeTotal = held + total,
    fraction = 0f,
    step = TapingStep.Waiting,
    leftOff = 0,
  )
}

/**
 * The count for an add of [total] videos to a tape that held [held] ready ones. [entries] are the
 * add's own parts, and no others, in the order they run: a video that needed no copy is not among them and counts
 * as ready. [unreadable] is the videos that could not be read before they were put on the tape.
 * [others] are the tape's own videos that are made ready again first: they are not counted as
 * videos of the add, but the bar and the line cover them.
 */
fun tapingCount(
  total: Int,
  held: Int,
  entries: List<PreparingPart>,
  unreadable: Int = 0,
  others: List<PreparingPart> = emptyList(),
): TapingCount {
  val of = total.coerceAtLeast(1)
  val skipped = (total - entries.size).coerceAtLeast(0)
  val ready = skipped + entries.count { it.progress == PrepareProgress.Ready }
  val failed = entries.count { it.progress is PrepareProgress.Failed }
  val done = ready + failed
  val othersDone = others.count { it.progress == PrepareProgress.Ready || it.progress is PrepareProgress.Failed }
  val current =
    (others + entries).firstOrNull {
      it.progress != PrepareProgress.Ready &&
        it.progress !is PrepareProgress.Failed
    }
  val step =
    when (current?.progress) {
      is PrepareProgress.Downloading -> TapingStep.Downloading
      is PrepareProgress.Copying -> TapingStep.Copying
      else -> TapingStep.Waiting
    }
  val partial = current?.progress?.fraction ?: 0f
  return TapingCount(
    position = (done + 1).coerceAtMost(of),
    of = of,
    onTape = held + ready,
    tapeTotal = held + total,
    fraction = ((done + othersDone + partial.coerceIn(0f, 1f)) / (of + others.size)).coerceIn(0f, 1f),
    step = step,
    leftOff = unreadable + failed,
  )
}
