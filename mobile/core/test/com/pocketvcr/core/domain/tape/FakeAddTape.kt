package com.pocketvcr.core.domain.tape

class FakeAddTape(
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
