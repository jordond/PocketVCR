package com.pocketvcr.core.domain.tape.shelf

import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapeRestoreOutcome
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
   * Takes tape [id] off the shelf and offers the Undo that puts it back. Null when it was not on the shelf.
   */
  suspend fun remove(id: TapeId): Tape?

  /**
   * Puts the tape back, unless a guest's shelf would then hold more than its limit and more than it held before the
   * removal, when the tape cannot come back. Null when the offer had ended.
   */
  suspend fun restore(
    id: TapeId,
    standing: Standing,
  ): TapeRestoreOutcome?

  /**
   * The offer closed, so the tape cannot come back.
   */
  suspend fun discard(id: TapeId)

  fun closeAll()
}
