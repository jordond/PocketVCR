package com.pocketvcr.core.platform.media

import com.pocketvcr.core.model.export.ExportFrom
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.play.PartToPlay
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlinx.coroutines.flow.first
import kotlin.time.Duration

/**
 * Fails every frame unless [draws] is set.
 */
internal class FakeExportPreviewer(
  var draws: Boolean = false,
) : ExportPreviewer {
  data class Request(
    val parts: List<PartToPlay>,
    val frame: PictureRatio,
    val from: ExportFrom,
    val look: VhsLook,
    val text: OnScreenText,
    val at: Duration,
    val heightPx: Int,
    val watermark: Boolean = false,
  ) {
    val video: VideoRef get() = parts.first().part.video
  }

  val requests = mutableListOf<Request>()

  var closed = 0

  override suspend fun frame(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: ExportFrom,
    look: VhsLook,
    text: OnScreenText,
    watermark: Boolean,
    at: Duration,
    heightPx: Int,
  ): ThumbnailOutcome {
    requests += Request(parts, frame, from, look, text, at, heightPx, watermark)
    if (!draws) return ThumbnailOutcome.Failed(MediaError.Unreadable)
    return ThumbnailOutcome.Made(VideoThumbnail(BlankImageBitmap()) { closed++ })
  }
}
