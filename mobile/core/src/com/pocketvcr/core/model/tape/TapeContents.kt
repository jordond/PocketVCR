package com.pocketvcr.core.model.tape

import androidx.compose.runtime.Immutable
import kotlin.time.Duration

@Immutable
internal data class PartEntry(
  // Fitted to its probed source.
  val part: TapePart,
  val gone: Boolean,
  /**
   * Null for a video that does not play: one that is gone or not ready. [number] and [start] read it, and
   * are null with it.
   */
  val playing: PlayingAt?,
  val unfit: Boolean,
) {
  val length: Duration
    get() = part.length

  val number: Int? get() = playing?.number

  val start: Duration? get() = playing?.start
}

/**
 * Fits each stored trim to [probed], what was found of each video on the device, so a trim saved after the
 * probe shows through.
 */
internal fun Tape.contents(
  missing: Set<PartId> = emptySet(),
  probed: Map<PartId, Duration> = emptyMap(),
): List<PartEntry> {
  val fitted = parts.map { it.fittedTo(probed[it.id]) }
  val plays = copy(parts = fitted).playable(missing)
  val starts = plays.marks()
  return parts.mapIndexed { index, stored ->
    val part = fitted[index]
    val at = plays.indexOfFirst { it.id == part.id }
    PartEntry(
      part = part,
      gone = part.id in missing,
      playing = starts.getOrNull(at)?.let { PlayingAt(number = at + 1, start = it) },
      unfit = stored.trimDiffers(part),
    )
  }
}

private fun TapePart.fittedTo(probed: Duration?): TapePart = probed?.let(::fitted) ?: this

private fun TapePart.trimDiffers(other: TapePart): Boolean = from != other.from || to != other.to
