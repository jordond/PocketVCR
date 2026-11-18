package com.pocketvcr.core.domain.tape

/** Stores the video through [addTape] and queues nothing, for a test of a screen and not of the queue. */
class FakeShelveVideo(
  private val addTape: AddTape,
) : ShelveVideo {
  override suspend fun invoke(
    video: VideoRef,
    reuse: TapeReuse,
  ): AddTapeOutcome = addTape(video, reuse)
}
