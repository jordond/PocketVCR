package com.pocketvcr.core.domain.tape.play

import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.play.PartLoss

/**
 * Opens nothing to find out which videos are gone.
 */
internal interface TapeAvailability {
  suspend fun lost(tape: Tape): PartLoss

  /**
   * A tape with none gone has no entry.
   */
  suspend fun lost(tapes: List<Tape>): Map<TapeId, PartLoss>
}
