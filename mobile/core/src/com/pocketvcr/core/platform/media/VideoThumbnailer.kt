package com.pocketvcr.core.platform.media

import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.tape.VideoRef
import kotlin.time.Duration

/** One frame of a video. The holder must [close] it once the image is no longer drawn. */
class Thumbnail(
  val image: ImageBitmap,
  private val release: () -> Unit,
) : AutoCloseable {
  override fun close() = release()
}

sealed interface ThumbnailOutcome {
  class Made(
    val thumbnail: Thumbnail,
  ) : ThumbnailOutcome

  data class Failed(
    val error: MediaError,
  ) : ThumbnailOutcome
}

interface VideoThumbnailer {
  /** The frame at [at], without the look, scaled to [heightPx] high. */
  suspend fun thumbnail(
    video: VideoRef,
    at: Duration,
    heightPx: Int,
  ): ThumbnailOutcome
}
