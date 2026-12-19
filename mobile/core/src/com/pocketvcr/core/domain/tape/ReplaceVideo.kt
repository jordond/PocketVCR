package com.pocketvcr.core.domain.tape

import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.ReplaceVideoOutcome
import com.pocketvcr.core.model.tape.ReplacedVideo
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.video.VideoRef

/**
 * Puts a picked video in a part in place of its video, as when that video was deleted or removed to free up space, and
 * offers to undo it. Create one per holder. The holder calls [closeAll] when it is gone for good.
 */
internal interface ReplaceVideo {
  /**
   * Refuses a [video] that another part of the tape holds, or that cannot be read. Returns once the part is stored,
   * not when the new video is ready.
   */
  suspend operator fun invoke(
    tape: TapeId,
    part: PartId,
    video: VideoRef,
  ): ReplaceVideoOutcome

  /**
   * Puts the part back as it was before, while [replaced] is on offer. False when the tape holds the old video in
   * another part by now. A part or tape that is gone is not said. A write that fails throws, and leaves it on offer.
   */
  suspend fun undo(replaced: ReplacedVideo): Boolean

  /**
   * The offer for [replaced] ran its time, so it can no longer be undone.
   */
  suspend fun discard(replaced: ReplacedVideo)

  fun closeAll()
}
