package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.media.VideoFormat
import com.pocketvcr.core.model.tape.video.VideoInfo
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.VideoProber
import dev.jordond.filmstrip.Filmstrip
import dev.jordond.filmstrip.media.MediaInfo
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
              picture.frameRate?.toDouble()?.toFloat(),
              format = result.info.format(),
            ),
          )
        }
      }
    }
  }
}

/**
 * Null for a file with no picture.
 */
internal fun MediaInfo.format(): VideoFormat? {
  val picture = video ?: return null
  return VideoFormat(
    videoCodec = picture.codec.kind.name,
    codecName = picture.codec.name,
    codedWidth = picture.codedSize.width,
    codedHeight = picture.codedSize.height,
    rotation = picture.rotationDegrees,
    frameRate = picture.frameRate?.toDouble()?.toFloat(),
    bitDepth = picture.bitDepth,
    colorSpace = picture.colorSpace.name,
    hdr = picture.hdrTransfer?.name,
    audioCodec = audio?.codec?.kind?.name,
  )
}

/**
 * The one mapping of a probe to a size. Null for a failure or a file with no picture.
 */
internal fun ProbeResult.displaySize(): IntSize? =
  (this as? ProbeResult.Success)
    ?.info
    ?.video
    ?.displaySize
    ?.let { IntSize(it.width, it.height) }
