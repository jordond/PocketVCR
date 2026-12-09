package com.pocketvcr.core.domain.tape.add

import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.prepare.PrepareBatch

internal sealed interface AddPickedOutcome {
  /**
   * The videos are on [tape] and [batch] is making them ready, or is null when none needed it. [added] are the parts
   * this add put on the tape, not the [held] count it had before. [unreadable] counts the videos
   * left off because they could not be read.
   */
  data class Started(
    val tape: TapeId,
    val batch: PrepareBatch?,
    val added: Set<PartId>,
    val held: Int,
    val unreadable: Int,
    /**
     * Set for a tape this add made that has no [batch] to cancel, so Cancel can still leave the shelf as it was. Null
     * for videos put on a tape that was there: they are stored not ready, so they always have a batch.
     */
    val undo: AddUndo?,
  ) : AddPickedOutcome {
    val total: Int get() = added.size
  }

  /**
   * No video could be read, or the tape is gone.
   */
  data object NothingAdded : AddPickedOutcome
}
