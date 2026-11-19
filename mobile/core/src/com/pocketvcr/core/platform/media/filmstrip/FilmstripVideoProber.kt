package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.VideoProber
import dev.jordond.filmstrip.Filmstrip
import dev.jordond.filmstrip.media.ProbeResult
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

@ContributesBinding(AppScope::class)
@Inject
internal class FilmstripVideoProber(
  private val filmstrip: Filmstrip,
  private val sources: VideoSourceResolver,
) : VideoProber {
  override suspend fun probe(video: VideoRef): ProbeOutcome {
    val source = sources.resolve(video) ?: return ProbeOutcome.Unplayable(MediaError.Unreadable)
    return when (val result = filmstrip.probe(source)) {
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
              result.info.duration,
              IntSize(picture.displaySize.width, picture.displaySize.height),
              picture.frameRate,
            ),
          )
        }
      }
    }
  }
}

/** The picture's size as it is shown, or null for a failure or a file with no picture. The one mapping of a probe to a size. */
internal fun ProbeResult.displaySize(): IntSize? =
  (this as? ProbeResult.Success)
    ?.info
    ?.video
    ?.displaySize
    ?.let { IntSize(it.width, it.height) }
