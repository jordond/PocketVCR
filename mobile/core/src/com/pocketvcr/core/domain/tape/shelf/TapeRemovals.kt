package com.pocketvcr.core.domain.tape.shelf

import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import kotlinx.coroutines.flow.StateFlow

/**
 * Create one per holder. The holder calls [closeAll] when it is gone for good.
 */
internal interface TapeRemovals {
  /**
   * Oldest first.
   */
  val offered: StateFlow<List<Tape>>

  /**
   * The tapes in [offered] that were removed as holding the only copy of a gone video.
   */
  val lastCopies: StateFlow<Set<TapeId>>

  /**
   * Takes tape [id] off the shelf and offers the Undo that puts it back. Null when it was not on the shelf.
   * [lastCopy] marks a tape that holds the only copy of a gone video, for as long as it is on offer.
   */
  suspend fun remove(
    id: TapeId,
    lastCopy: Boolean = false,
  ): Tape?

  /**
   * Puts the tape back. Does nothing when the offer had ended.
   */
  suspend fun restore(id: TapeId)

  /**
   * The offer closed, so the tape cannot come back.
   */
  suspend fun discard(id: TapeId)

  fun closeAll()
}
