package com.pocketvcr.core.platform.media

import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.video.VideoRef

internal class FakeVideoProber(
  var outcome: ProbeOutcome = ProbeOutcome.Unplayable(MediaError.Unreadable),
) : VideoProber {
  val probed = mutableListOf<VideoRef>()

  /**
   * Overrides [outcome] per video.
   */
  val outcomes = mutableMapOf<VideoRef, ProbeOutcome>()

  override suspend fun probe(video: VideoRef): ProbeOutcome {
    probed += video
    return outcomes[video] ?: outcome
  }
}
