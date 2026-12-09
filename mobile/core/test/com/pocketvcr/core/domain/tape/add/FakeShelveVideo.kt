package com.pocketvcr.core.domain.tape.add

import com.pocketvcr.core.model.tape.add.AddTapeOutcome
import com.pocketvcr.core.model.tape.add.NewLabel
import com.pocketvcr.core.model.tape.add.TapeReuse
import com.pocketvcr.core.model.tape.video.VideoRef

/**
 * Queues nothing, for a test of a screen and not of the queue.
 */
internal class FakeShelveVideo(
  private val addTape: AddTape,
) : ShelveVideo {
  override suspend fun invoke(
    video: VideoRef,
    reuse: TapeReuse,
    label: NewLabel?,
  ): AddTapeOutcome = addTape(video, reuse, label)
}
