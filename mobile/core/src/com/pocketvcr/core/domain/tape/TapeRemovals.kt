package com.pocketvcr.core.domain.tape

import com.pocketvcr.core.domain.membership.Standing
import kotlinx.coroutines.flow.StateFlow

/**
 * The tapes that were removed from the shelf and can still be put back. One is made for each
 * holder, which calls [closeAll] when it is gone for good.
 */
interface TapeRemovals {
  /** The removed tapes that can still be put back, oldest first. */
  val offered: StateFlow<List<Tape>>

  /** Takes tape [id] off the shelf and offers to put it back. Null when it was not on the shelf. */
  suspend fun remove(id: TapeId): Tape?

  /**
   * Puts the tape back, unless a guest's shelf would then hold more than its limit and more than it
   * held before the removal, when the tape cannot come back. Null when the offer had ended.
   */
  suspend fun restore(
    id: TapeId,
    standing: Standing,
  ): TapeRestore?

  /** The offer closed, so the tape cannot come back. */
  suspend fun discard(id: TapeId)

  /** Ends every offer that is still open. */
  fun closeAll()
}
