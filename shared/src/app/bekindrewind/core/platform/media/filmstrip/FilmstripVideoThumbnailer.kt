package app.bekindrewind.core.platform.media.filmstrip

import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.media.MediaError
import app.bekindrewind.core.platform.media.Thumbnail
import app.bekindrewind.core.platform.media.ThumbnailOutcome
import app.bekindrewind.core.platform.media.VideoThumbnailer
import dev.jordond.filmstrip.compose.toImageBitmap
import dev.jordond.filmstrip.media.FrameResult
import dev.jordond.filmstrip.still.FrameRenderer
import dev.jordond.filmstrip.still.frame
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
  ): ThumbnailOutcome {
    val source = sources.resolve(video) ?: return ThumbnailOutcome.Failed(MediaError.Unreadable)
    return when (val result = frames.frame(source, at, heightPx)) {
      is FrameResult.Failure -> {
        ThumbnailOutcome.Failed(result.error.toMediaError())
      }
      is FrameResult.Success -> {
        val bitmap = result.image.toImageBitmap()
        if (bitmap == null) {
          result.image.close()
          ThumbnailOutcome.Failed(MediaError.Unknown(Undrawable))
        } else {
          // On Android the bitmap is the frame's own memory, so the frame stays open as
          // long as the thumbnail does.
          ThumbnailOutcome.Made(Thumbnail(bitmap, result.image::close))
        }
      }
    }
  }
}
