package app.bekindrewind.core.platform.media

import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.tape.VideoRef
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlin.time.Duration

class FakeVideoProber(
  var outcome: ProbeOutcome = ProbeOutcome.Unplayable(MediaError.Unreadable),
) : VideoProber {
  val probed = mutableListOf<VideoRef>()

  override suspend fun probe(video: VideoRef): ProbeOutcome {
    probed += video
    return outcome
  }
}

class FakeVideoThumbnailer(
  var outcome: ThumbnailOutcome = ThumbnailOutcome.Failed(MediaError.Unreadable),
) : VideoThumbnailer {
  data class Request(
    val video: VideoRef,
    val at: Duration,
    val heightPx: Int,
  )

  val requests = mutableListOf<Request>()

  override suspend fun thumbnail(
    video: VideoRef,
    at: Duration,
    heightPx: Int,
  ): ThumbnailOutcome {
    requests += Request(video, at, heightPx)
    return outcome
  }
}

/** Replays [script] for every export. */
class FakeTapeExporter(
  var script: List<ExportProgress> = emptyList(),
) : TapeExporter {
  data class Request(
    val video: VideoRef,
    val look: VhsLook,
    val quality: ExportQuality,
  )

  val requests = mutableListOf<Request>()

  override fun export(
    video: VideoRef,
    look: VhsLook,
    quality: ExportQuality,
  ): Flow<ExportProgress> {
    requests += Request(video, look, quality)
    return script.asFlow()
  }
}
