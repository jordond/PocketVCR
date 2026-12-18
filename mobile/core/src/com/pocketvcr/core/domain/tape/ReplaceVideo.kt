package com.pocketvcr.core.domain.tape

import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.ReplaceVideoOutcome
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.video.VideoRef

/**
 * Puts a picked video in a part in place of its video, as when that video was deleted or removed to free up space.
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
}
