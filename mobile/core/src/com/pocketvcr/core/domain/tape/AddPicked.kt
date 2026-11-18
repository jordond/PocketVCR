package com.pocketvcr.core.domain.tape

/**
 * Puts videos picked together on one tape: a new one, or [onto] a tape that is on the shelf. The
 * add is registered with [PrepareParts] before it is stored, so the copies are made as one
 * batch.
 */
interface AddPicked {
  suspend operator fun invoke(
    videos: List<VideoRef>,
    onto: Tape?,
  ): AddPickedOutcome
}

/** Takes back what an add put on the shelf: the tape it made, or the videos it put on a tape that was there. */
fun interface AddUndo {
  suspend operator fun invoke()
}

sealed interface AddPickedOutcome {
  /**
   * The videos are on [tape] and [batch] is making them ready, or is null when none needed it.
   * [added] are the parts this add put on the tape, and not the ones it held before, of which there
   * were [held]. The lists are the videos that were left off: unreadable, or past the tape's limit,
   * or past a guest's shelf.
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
     * For a tape this add made that has no [batch], which cannot be cancelled, so that Cancel can
     * still leave the shelf as it was. Null for videos put on a tape that was there: they are
     * stored not ready, so they always have a batch.
     */
    val undo: AddUndo?,
  ) : AddPickedOutcome {
    val total: Int get() = added.size

    /** Every video that was left off for a limit. */
    val leftOff: List<VideoRef> get() = tapeFull + shelfFull
  }

  /** A guest's shelf has no room for even the first video. */
  data object ShelfFull : AddPickedOutcome

  /** No video could be read, or the tape is gone. */
  data object NothingAdded : AddPickedOutcome
}
