package com.pocketvcr.feature.library.ui

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PrepareProgress
import com.pocketvcr.core.domain.tape.PreparingPart
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.unmade

/** The videos whose copy failed, by tape, and which of them the shelf's sleeves have already said so for. */
@Immutable
internal data class FailedAdds(
  /** The videos whose copy failed, left off their tape or still on it, until they are dismissed or tried again in the list. */
  val failed: Map<TapeId, Set<PartId>> = emptyMap(),
  /** The failed videos whose tape's list has been opened since, so the sleeve no longer says so. */
  val seen: Set<PartId> = emptySet(),
) {
  /**
   * How many videos were left off [tape] and have not been seen. A video that is on the tape and
   * whose copy failed is not one of them: the sleeve counts it among the ones that are not ready.
   */
  fun notAddedTo(tape: Tape): Int {
    val unseen = failed[tape.id].orEmpty() - seen
    if (unseen.isEmpty()) return 0
    return unseen.count { video -> tape.parts.none { it.id == video } }
  }

  /** The list of [tape] is being opened. */
  fun seeing(tape: TapeId): FailedAdds = copy(seen = seen + failed[tape].orEmpty())
}

/** The videos a sleeve does not count as ready though they may be marked so: waited for, being made, stopped and held, or failed. */
internal fun List<PreparingPart>.unmadeByTape(): Map<TapeId, Set<PartId>> =
  filter { it.progress.unmade }
    .groupBy({ it.tape }, { it.part })
    .mapValues { (_, unmade) -> unmade.toSet() }

internal fun List<PreparingPart>.failedByTape(): Map<TapeId, Set<PartId>> =
  filter { it.progress is PrepareProgress.Failed }
    .groupBy({ it.tape }, { it.part })
    .mapValues { (_, failed) -> failed.toSet() }
