package app.bekindrewind.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.tape.VideoInfo
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.media.MediaError
import app.bekindrewind.core.platform.media.ProbeOutcome
import app.bekindrewind.core.platform.media.VideoProber
import dev.jordond.filmstrip.Filmstrip
import dev.jordond.filmstrip.media.ProbeResult
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

@ContributesBinding(AppScope::class)
@Inject
internal class FilmstripVideoProber(
  private val filmstrip: Filmstrip,
) : VideoProber {
  override suspend fun probe(video: VideoRef): ProbeOutcome =
    when (val result = filmstrip.probe(video.toMediaSource())) {
      is ProbeResult.Failure -> {
        ProbeOutcome.Unplayable(result.error.toMediaError())
      }
      is ProbeResult.Success -> {
        val picture = result.info.video
        if (picture == null) {
          ProbeOutcome.Unplayable(MediaError.Unsupported)
        } else {
          ProbeOutcome.Playable(
            VideoInfo(
              duration = result.info.duration,
              displaySize = IntSize(picture.displaySize.width, picture.displaySize.height),
              frameRate = picture.frameRate,
            ),
          )
        }
      }
    }
}
