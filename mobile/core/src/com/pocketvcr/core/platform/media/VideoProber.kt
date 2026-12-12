package com.pocketvcr.core.platform.media

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.media.VideoFormat
import com.pocketvcr.core.model.tape.video.VideoInfo
import com.pocketvcr.core.model.tape.video.VideoRef

@Immutable
internal sealed interface ProbeOutcome {
  data class Playable(
    val info: VideoInfo,
  ) : ProbeOutcome

  /**
   * [format] is null when the video was not read far enough to tell.
   */
  data class Unplayable(
    val error: MediaError,
    val format: VideoFormat? = null,
  ) : ProbeOutcome
}

internal interface VideoProber {
  suspend fun probe(video: VideoRef): ProbeOutcome
}

internal suspend fun VideoProber.infoOrNull(video: VideoRef): VideoInfo? =
  (probe(video) as? ProbeOutcome.Playable)?.info
