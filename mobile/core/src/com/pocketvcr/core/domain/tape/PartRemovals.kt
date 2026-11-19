package com.pocketvcr.core.domain.tape

import com.pocketvcr.core.domain.membership.Standing

/**
 * The videos taken off a tape, which can be put back while they are on offer. One is made
 * for each holder, which calls [closeAll] when it is gone for good.
 */
interface PartRemovals {
  /**
   * Takes [part] off [tape] and offers to put it back. A video whose copy [failed] takes its
   * failure with it. Null when it was not on the tape.
   */
  suspend fun takeOff(
    tape: TapeId,
    part: PartId,
    failed: Boolean,
  ): RemovedPart?

  /**
   * Puts the videos of [parts] that are still on offer back with their trims, the newest first so
   * that each goes to the place it came from. A guest's shelf takes back no more than its limit, or
   * than it held before they were taken off. A video that came back without its copy is made
   * ready again, and one that cannot come back is deleted.
   *
   * Gives how many could not be put back for each reason that is said, in the order first met. A
   * tape that is not on the shelf any more is not said.
   */
  suspend fun putBack(
    parts: List<RemovedPart>,
    standing: Standing,
  ): Map<PartRestore, Int>

  /** The offer for [parts] ran its time, so the ones still on it cannot come back. */
  suspend fun discard(parts: List<RemovedPart>)

  /** Ends every offer that is still open. */
  fun closeAll()
}
