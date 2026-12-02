package com.pocketvcr.core.platform.media

import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.PictureTurn
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlin.time.Duration

/**
 * The holder must [close] it once the image is no longer drawn.
 */
internal class VideoThumbnail(
  val image: ImageBitmap,
  private val release: () -> Unit,
) : AutoCloseable {
  override fun close() = release()
}

internal sealed interface ThumbnailOutcome {
  class Made(
    val thumbnail: VideoThumbnail,
  ) : ThumbnailOutcome

  data class Failed(
    val error: MediaError,
  ) : ThumbnailOutcome
}

internal interface VideoThumbnailer {
  suspend fun thumbnail(
    video: VideoRef,
    at: Duration,
    heightPx: Int,
    turn: PictureTurn = PictureTurn.None,
  ): ThumbnailOutcome
}
