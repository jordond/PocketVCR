package com.pocketvcr.core.platform.media

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef

@Immutable
sealed interface ProbeOutcome {
  data class Playable(
    val info: VideoInfo,
  ) : ProbeOutcome

  data class Unplayable(
    val error: MediaError,
  ) : ProbeOutcome
}

interface VideoProber {
  suspend fun probe(video: VideoRef): ProbeOutcome
}
