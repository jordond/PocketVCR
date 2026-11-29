package com.pocketvcr.core.domain.tape.add

import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.prepare.PrepareBatch
import com.pocketvcr.core.model.tape.video.VideoRef

internal sealed interface AddPickedOutcome {
  /**
   * The videos are on [tape] and [batch] is making them ready, or is null when none needed it. [added] are the parts
   * this add put on the tape, not the [held] count it had before. The lists are the videos left off: unreadable, past
   * the tape's limit, or past a guest's shelf.
   */
  data class Started(
    val tape: TapeId,
    val batch: PrepareBatch?,
    val added: Set<PartId>,
    val held: Int,
    val unreadable: Int,
    val tapeFull: List<VideoRef>,
    val shelfFull: List<VideoRef>,
    /**
     * Set for a tape this add made that has no [batch] to cancel, so Cancel can still leave the shelf as it was. Null
     * for videos put on a tape that was there: they are stored not ready, so they always have a batch.
     */
    val undo: AddUndo?,
  ) : AddPickedOutcome {
    val total: Int get() = added.size

    val leftOff: List<VideoRef> get() = tapeFull + shelfFull
  }

  /**
   * A guest's shelf has no room for even the first video.
   */
  data object ShelfFull : AddPickedOutcome

  /**
   * No video could be read, or the tape is gone.
   */
  data object NothingAdded : AddPickedOutcome
}
