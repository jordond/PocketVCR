package com.pocketvcr.core.domain.tape.play

import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.play.PartLoss

/**
 * Opens nothing to find out which videos are gone. A gone video whose whole copy is held is not lost: it is in
 * [PartLoss.copyOnly], and plays, trims and exports from the copy.
 */
internal interface TapeAvailability {
  suspend fun lost(tape: Tape): PartLoss

  /**
   * A tape with none gone and none held only as a copy has no entry.
   */
  suspend fun lost(tapes: List<Tape>): Map<TapeId, PartLoss>
}
