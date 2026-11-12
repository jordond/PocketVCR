package app.bekindrewind.core.platform.media

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.colorspace.ColorSpace
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.tape.Tape
import app.bekindrewind.core.domain.tape.TapeId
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
