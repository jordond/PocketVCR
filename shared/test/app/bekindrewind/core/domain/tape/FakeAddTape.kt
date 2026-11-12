package app.bekindrewind.core.domain.tape

class FakeAddTape(
  var outcome: (VideoRef) -> AddTapeOutcome = { AddTapeOutcome.Unreadable },
) : AddTape {
  val added = mutableListOf<VideoRef>()

  override suspend fun invoke(video: VideoRef): AddTapeOutcome {
    added += video
    return outcome(video)
  }
}
