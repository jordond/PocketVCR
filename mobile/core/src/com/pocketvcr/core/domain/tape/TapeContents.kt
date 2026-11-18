package com.pocketvcr.core.domain.tape

import androidx.compose.runtime.Immutable
import kotlin.time.Duration

/** One video of a tape as the list and the deck show it. */
@Immutable
data class PartEntry(
  /** As it plays, fitted to its probed source. */
  val part: TapePart,
  /** The video cannot be reached any more. */
  val gone: Boolean,
  /** Among the videos that play, from 1. A gone or not-ready video has none. */
  val number: Int?,
  /** Where it starts on the tape, counted over the videos that play. Null when it does not play. */
  val start: Duration?,
  /** Its stored trim no longer fits its source. */
  val unfit: Boolean,
) {
  val length: Duration
    get() = part.length
}

/**
 * The tape's videos in order. [probed] holds what was found of each video on the device, by part;
 * the stored trim is fitted to it here, so a trim saved after the probe shows through.
 */
fun Tape.contents(
  missing: Set<PartId> = emptySet(),
  probed: Map<PartId, Duration> = emptyMap(),
): List<PartEntry> {
  val playing = parts.map { it.fittedTo(probed[it.id]) }
  val plays = copy(parts = playing).playable(missing)
  val starts = plays.marks()
  return parts.mapIndexed { index, stored ->
    val part = playing[index]
    val at = plays.indexOfFirst { it.id == part.id }
    PartEntry(
      part = part,
      gone = part.id in missing,
      number = (at + 1).takeIf { at >= 0 },
      start = starts.getOrNull(at),
      unfit = stored.trimDiffers(part),
    )
  }
}

/** The parts whose stored trim no longer fits what was [probed]. */
fun Tape.unfitParts(probed: Map<PartId, Duration>): Set<PartId> =
  parts.filter { it.trimDiffers(it.fittedTo(probed[it.id])) }.mapTo(mutableSetOf()) { it.id }

private fun TapePart.fittedTo(probed: Duration?): TapePart = probed?.let(::fitted) ?: this

private fun TapePart.trimDiffers(other: TapePart): Boolean = from != other.from || to != other.to

/** How much of a tape's video is gone, for its sleeve. */
@Immutable
sealed interface VideoLoss {
  data object None : VideoLoss

  /** [gone] of [of] videos. The tape still opens and plays. */
  data class Some(
    val gone: Int,
    val of: Int,
  ) : VideoLoss

  /** Every video. The tape is missing. */
  data object All : VideoLoss
}

fun Tape.lossOf(missing: Set<PartId>): VideoLoss {
  val gone = parts.count { it.id in missing }
  return when (gone) {
    0 -> VideoLoss.None
    parts.size -> VideoLoss.All
    else -> VideoLoss.Some(gone, parts.size)
  }
}

/**
 * Probes the parts of a tape when it loads and says how long each video is now. A part that is
 * [missing], not ready or still in iCloud is not probed, and one that cannot be probed is left
 * out, so it stays as stored. The stored trim is never rewritten.
 */
interface FitParts {
  suspend operator fun invoke(
    tape: Tape,
    missing: Set<PartId> = emptySet(),
  ): Map<PartId, Duration>
}
