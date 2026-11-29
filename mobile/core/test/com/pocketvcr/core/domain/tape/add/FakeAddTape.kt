package com.pocketvcr.core.domain.tape.add

import com.pocketvcr.core.model.tape.add.AddTapeOutcome
import com.pocketvcr.core.model.tape.add.TapeReuse
import com.pocketvcr.core.model.tape.video.VideoRef

internal class FakeAddTape(
  var outcome: (VideoRef) -> AddTapeOutcome = { AddTapeOutcome.Unreadable },
) : AddTape {
  val added = mutableListOf<VideoRef>()

  val reuses = mutableListOf<TapeReuse>()

  override suspend fun invoke(
    video: VideoRef,
    reuse: TapeReuse,
  ): AddTapeOutcome {
    added += video
    reuses += reuse
    return outcome(video)
  }
}
