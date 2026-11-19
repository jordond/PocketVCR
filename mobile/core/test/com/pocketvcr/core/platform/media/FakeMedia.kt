package com.pocketvcr.core.platform.media

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.colorspace.ColorSpace
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import com.pocketvcr.core.domain.export.ExportQuality
import com.pocketvcr.core.domain.export.OnScreenText
import com.pocketvcr.core.domain.export.PartSource
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PartToPlay
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeLabels
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.asLabelSource
import com.pocketvcr.core.domain.tape.labelOutdated
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.first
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
    val parts: List<PartToPlay>,
    val frame: PictureRatio,
    val source: PartSource,
    val look: VhsLook,
    val text: OnScreenText,
    val at: Duration,
    val heightPx: Int,
    val watermark: Boolean = false,
  ) {
    val video: VideoRef get() = parts.first().part.video
  }

  val requests = mutableListOf<Request>()

  /** How many of the frames made were closed by their holder. */
  var closed = 0

  override suspend fun frame(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    source: PartSource,
    look: VhsLook,
    text: OnScreenText,
    watermark: Boolean,
    at: Duration,
    heightPx: Int,
  ): ThumbnailOutcome {
    requests += Request(parts, frame, source, look, text, at, heightPx, watermark)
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
    val parts: List<PartToPlay>,
    val frame: PictureRatio,
    val source: PartSource,
    val look: VhsLook,
    val quality: ExportQuality,
    val text: OnScreenText,
    val output: VideoRef,
    val watermark: Boolean = false,
  ) {
    val video: VideoRef get() = parts.first().part.video
  }

  data class EstimateRequest(
    val parts: List<PartToPlay>,
    val frame: PictureRatio,
    val source: PartSource,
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
    parts: List<PartToPlay>,
    frame: PictureRatio,
    source: PartSource,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
    watermark: Boolean,
    output: VideoRef,
  ): Flow<ExportProgress> {
    requests += Request(parts, frame, source, look, quality, text, output, watermark)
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
    parts: List<PartToPlay>,
    frame: PictureRatio,
    source: PartSource,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
  ): Long? {
    estimates += EstimateRequest(parts, frame, source, look, quality, text)
    return estimate
  }

  /** The height of the frame the tape has, or null when it cannot be told. */
  var frameHeight: Int? = null

  override suspend fun frameHeight(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    source: PartSource,
    look: VhsLook,
  ): Int? = frameHeight
}

/**
 * Files of label pictures. [make] gives [picture], which is on [onDisk] only once it has finished,
 * as a real one is only put in place whole. [hold] stops it part way through.
 */
class FakeLabelPictures(
  var picture: ImageBitmap? = null,
) : LabelPictures {
  val made = mutableListOf<TapeId>()
  val deleted = mutableListOf<TapeId>()
  var spared: Set<TapeId>? = null
  var onDisk: ImageBitmap? = null
  var hold: CompletableDeferred<Unit>? = null

  override suspend fun stored(tape: TapeId): ImageBitmap? = onDisk

  override suspend fun make(
    tape: TapeId,
    part: TapePart,
  ): ImageBitmap? {
    made += tape
    hold?.await()
    val taken = picture ?: return null
    onDisk = taken
    return taken
  }

  override suspend fun delete(tape: TapeId) {
    deleted += tape
  }

  override suspend fun deleteAllExcept(tapes: Set<TapeId>) {
    spared = tapes
  }
}

/**
 * Hands [picture] to every tape, or none when it is null. When it is given a [repository] it
 * records the first video as the source of a picture it updates on a tape whose label is out of
 * date, as the real one does.
 */
class FakeTapeLabels(
  var picture: ImageBitmap? = null,
  private val repository: TapeRepository? = null,
) : TapeLabels {
  val made = mutableListOf<TapeId>()
  val updated = mutableListOf<TapeId>()

  override suspend fun picture(tape: Tape): ImageBitmap? {
    made += tape.id
    return picture
  }

  override suspend fun update(id: TapeId): ImageBitmap? {
    updated += id
    val tape = repository?.tape(id)?.first()
    if (picture != null && tape != null &&
      tape.labelOutdated
    ) {
      repository?.setLabelSource(id, tape.parts.first().asLabelSource())
    }
    return picture
  }
}

/** Hands [picture] to every part, or none when it is null. */
class FakePartPictures(
  var picture: ImageBitmap? = null,
) : PartPictures {
  val made = mutableListOf<PartId>()
  val deleted = mutableListOf<PartId>()
  var spared: Set<PartId>? = null

  override suspend fun picture(part: TapePart): ImageBitmap? {
    made += part.id
    return picture
  }

  override suspend fun delete(part: PartId) {
    deleted += part
  }

  override suspend fun deleteAllExcept(parts: Set<PartId>) {
    spared = parts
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
