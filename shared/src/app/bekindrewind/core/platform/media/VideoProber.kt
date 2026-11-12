package app.bekindrewind.core.platform.media

import androidx.compose.runtime.Immutable
import app.bekindrewind.core.domain.tape.VideoInfo
import app.bekindrewind.core.domain.tape.VideoRef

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
