package com.pocketvcr.core.domain.tape

import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.ReplaceVideoOutcome
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.video.VideoRef

/**
 * Records each ask and answers [outcome], replacing nothing.
 */
internal class FakeReplaceVideo(
  var outcome: ReplaceVideoOutcome = ReplaceVideoOutcome.Replaced(trimCleared = false),
) : ReplaceVideo {
  val asked = mutableListOf<Triple<TapeId, PartId, VideoRef>>()

  override suspend fun invoke(
    tape: TapeId,
    part: PartId,
    video: VideoRef,
  ): ReplaceVideoOutcome {
    asked += Triple(tape, part, video)
    return outcome
  }
}
