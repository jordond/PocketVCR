package com.pocketvcr.core.domain.tape.add

import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.PartRestoreOutcome
import com.pocketvcr.core.model.tape.RemovedPart
import com.pocketvcr.core.model.tape.TapeId

/**
 * Create one per holder. The holder calls [closeAll] when it is gone for good.
 */
internal interface PartRemovals {
  /**
   * Takes [part] off [tape] and offers to put it back. A video whose copy [failed] takes its failure with it. Null when
   * it was not on the tape.
   */
  suspend fun takeOff(
    tape: TapeId,
    part: PartId,
    failed: Boolean,
  ): RemovedPart?

  /**
   * Puts the videos of [parts] still on offer back with their trims, newest first so each goes to the place it came
   * from. A guest's shelf takes back no more than its limit, or than it held before they were taken off. A video that
   * came back without its copy is made ready again, and one that cannot come back is deleted.
   *
   * Gives how many could not be put back for each reason that is said, in the order first met. A tape no longer on the
   * shelf is not said. A write that fails part-way throws, and leaves every video of [parts] that did not go back on
   * offer, so it can be put back again.
   */
  suspend fun putBack(
    parts: List<RemovedPart>,
    standing: Standing,
  ): Map<PartRestoreOutcome, Int>

  fun onOffer(parts: List<RemovedPart>): List<RemovedPart>

  /**
   * The offer for [parts] ran its time, so the ones still on it cannot come back.
   */
  suspend fun discard(parts: List<RemovedPart>)

  fun closeAll()
}
