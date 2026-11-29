package com.pocketvcr.feature.library.ui.common

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.model.tape.prepare.PreparingPart
import com.pocketvcr.core.model.tape.prepare.unmade

@Immutable
internal data class FailedAdds(
  // Left off their tape or still on it, until dismissed or tried again in the list.
  val failed: Map<TapeId, Set<PartId>> = emptyMap(),
  // Their tape's list has been opened since, so the sleeve no longer says so.
  val seen: Set<PartId> = emptySet(),
) {
  /**
   * Counts the videos left off [tape] and not seen. A video on the tape whose copy failed is not one:
   * the sleeve counts it among the ones that are not ready.
   */
  fun notAddedTo(tape: Tape): Int {
    val unseen = failed[tape.id].orEmpty() - seen
    if (unseen.isEmpty()) return 0
    return unseen.count { video -> tape.parts.none { it.id == video } }
  }

  fun seeing(tape: TapeId): FailedAdds = copy(seen = seen + failed[tape].orEmpty())
}

/**
 * Gives the videos a sleeve does not count as ready though they may be marked so: waited for, being
 * made, stopped and held, or failed.
 */
internal fun List<PreparingPart>.unmadeByTape(): Map<TapeId, Set<PartId>> =
  filter { it.progress.unmade }
    .groupBy({ it.tape }, { it.part })
    .mapValues { (_, unmade) -> unmade.toSet() }

internal fun List<PreparingPart>.failedByTape(): Map<TapeId, Set<PartId>> =
  filter { it.progress is PrepareProgress.Failed }
    .groupBy({ it.tape }, { it.part })
    .mapValues { (_, failed) -> failed.toSet() }
