package com.pocketvcr.core.domain.tape.add

import com.pocketvcr.core.model.tape.add.AddTapeOutcome
import com.pocketvcr.core.model.tape.add.NewLabel
import com.pocketvcr.core.model.tape.add.TapeReuse
import com.pocketvcr.core.model.tape.video.VideoRef

internal class FakeAddTape(
  var outcome: (VideoRef) -> AddTapeOutcome = { AddTapeOutcome.Unreadable },
) : AddTape {
  val added = mutableListOf<VideoRef>()

  val reuses = mutableListOf<TapeReuse>()

  val labels = mutableListOf<NewLabel?>()

  override suspend fun invoke(
    video: VideoRef,
    reuse: TapeReuse,
    label: NewLabel?,
  ): AddTapeOutcome {
    added += video
    reuses += reuse
    labels += label
    return outcome(video)
  }
}
