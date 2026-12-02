package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.PictureTurn
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.ThumbnailOutcome
import com.pocketvcr.core.platform.media.VideoThumbnail
import com.pocketvcr.core.platform.media.VideoThumbnailer
import dev.jordond.filmstrip.compose.toImageBitmap
import dev.jordond.filmstrip.media.FrameResult
import dev.jordond.filmstrip.still.FrameRenderer
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlin.time.Duration

private const val Undrawable = "the frame could not be drawn"

@ContributesBinding(AppScope::class)
@Inject
internal class FilmstripVideoThumbnailer(
  private val frames: FrameRenderer,
  private val sources: VideoSourceResolver,
) : VideoThumbnailer {
  override suspend fun thumbnail(
    video: VideoRef,
    at: Duration,
    heightPx: Int,
    turn: PictureTurn,
  ): ThumbnailOutcome {
    val source = sources.resolve(video) ?: return ThumbnailOutcome.Failed(MediaError.Unreadable)
    return frames.frame(turnedClip(source, turn), at, heightPx).toThumbnailOutcome()
  }
}

internal fun FrameResult.toThumbnailOutcome(): ThumbnailOutcome =
  when (this) {
    is FrameResult.Failure -> {
      ThumbnailOutcome.Failed(error.toMediaError())
    }
    is FrameResult.Success -> {
      val bitmap = image.toImageBitmap()
      if (bitmap == null) {
        image.close()
        ThumbnailOutcome.Failed(MediaError.Unknown(Undrawable))
      } else {
        // On Android the bitmap is the frame's own memory, so the frame stays open as
        // long as the thumbnail does.
        ThumbnailOutcome.Made(VideoThumbnail(bitmap, image::close))
      }
    }
  }
