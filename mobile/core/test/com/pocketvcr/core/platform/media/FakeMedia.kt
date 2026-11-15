package com.pocketvcr.core.platform.media

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.colorspace.ColorSpace
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoRef
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asFlow
import kotlin.time.Duration

class FakeVideoProber(
  var outcome: ProbeOutcome = ProbeOutcome.Unplayable(MediaError.Unreadable),
) : VideoProber {
  val probed = mutableListOf<VideoRef>()

  /** What a video gets in place of [outcome]. */
  val outcomes = mutableMapOf<VideoRef, ProbeOutcome>()

  override suspend fun probe(video: VideoRef): ProbeOutcome {
    probed += video
    return outcomes[video] ?: outcome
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

/** Fails every frame, or makes a new image for each when [draws] is set. */
class FakeExportPreviewer(
  var draws: Boolean = false,
) : ExportPreviewer {
  data class Request(
    val video: VideoRef,
    val look: VhsLook,
    val text: OnScreenText,
    val at: Duration,
    val heightPx: Int,
    val watermark: Boolean = false,
  )

  val requests = mutableListOf<Request>()

  /** How many of the frames made were closed by their holder. */
  var closed = 0

  override suspend fun frame(
    video: VideoRef,
    look: VhsLook,
    text: OnScreenText,
    watermark: Boolean,
    at: Duration,
    heightPx: Int,
  ): ThumbnailOutcome {
    requests += Request(video, look, text, at, heightPx, watermark)
    if (!draws) return ThumbnailOutcome.Failed(MediaError.Unreadable)
    return ThumbnailOutcome.Made(Thumbnail(BlankImageBitmap()) { closed++ })
  }
}

/** Replays [script] for every export, or follows [live] when a test sets it to step an export by hand. */
class FakeTapeExporter(
  var script: List<ExportProgress> = emptyList(),
  var estimate: Long? = null,
) : TapeExporter {
  data class Request(
    val video: VideoRef,
    val look: VhsLook,
    val quality: ExportQuality,
    val text: OnScreenText,
    val output: VideoRef,
    val watermark: Boolean = false,
  )

  data class EstimateRequest(
    val video: VideoRef,
    val look: VhsLook,
    val quality: ExportQuality,
    val text: OnScreenText,
  )

  data class CopyRequest(
    val video: VideoRef,
    val heightPx: Int,
    val output: VideoRef,
  )

  val requests = mutableListOf<Request>()
  val copies = mutableListOf<CopyRequest>()
  val estimates = mutableListOf<EstimateRequest>()

  /** When set, exports emit what a test sends to it instead of [script], and run until it cancels them. */
  var live: MutableSharedFlow<ExportProgress>? = null

  override fun export(
    video: VideoRef,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
    watermark: Boolean,
    output: VideoRef,
  ): Flow<ExportProgress> {
    requests += Request(video, look, quality, text, output, watermark)
    return live ?: script.asFlow()
  }

  override fun copy(
    video: VideoRef,
    heightPx: Int,
    output: VideoRef,
  ): Flow<ExportProgress> {
    copies += CopyRequest(video, heightPx, output)
    return live ?: script.asFlow()
  }

  override suspend fun estimate(
    video: VideoRef,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
  ): Long? {
    estimates += EstimateRequest(video, look, quality, text)
    return estimate
  }
}

/** Hands [picture] to every tape, or none when it is null. */
class FakeLabelPictures(
  var picture: ImageBitmap? = null,
) : LabelPictures {
  val made = mutableListOf<TapeId>()
  val deleted = mutableListOf<TapeId>()

  override suspend fun picture(tape: Tape): ImageBitmap? {
    made += tape.id
    return picture
  }

  override suspend fun delete(tape: TapeId) {
    deleted += tape
  }

  var spared: Set<TapeId>? = null

  override suspend fun deleteAllExcept(tapes: Set<TapeId>) {
    spared = tapes
  }
}

/** An image with no pixels. A real one needs Skia's native library, which a JVM test does not load. */
class BlankImageBitmap : ImageBitmap {
  override val width: Int = 1
  override val height: Int = 1
  override val colorSpace: ColorSpace = ColorSpaces.Srgb
  override val hasAlpha: Boolean = false
  override val config: ImageBitmapConfig = ImageBitmapConfig.Argb8888

  override fun readPixels(
    buffer: IntArray,
    startX: Int,
    startY: Int,
    width: Int,
    height: Int,
    bufferOffset: Int,
    stride: Int,
  ) = Unit

  override fun prepareToDraw() = Unit
}
