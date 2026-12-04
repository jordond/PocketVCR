package com.pocketvcr.core.platform.media

import com.pocketvcr.core.model.export.ExportFrom
import com.pocketvcr.core.model.export.ExportQuality
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.play.PartToPlay
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.first

internal class FakeTapeExporter(
  var script: List<ExportProgress> = emptyList(),
  var estimate: Long? = null,
) : TapeExporter {
  data class Request(
    val parts: List<PartToPlay>,
    val frame: PictureRatio,
    val from: ExportFrom,
    val look: VhsLook,
    val quality: ExportQuality,
    val text: OnScreenText,
    val output: VideoRef,
    val watermark: Boolean = false,
    val leader: Boolean = false,
  ) {
    val video: VideoRef get() = parts.first().part.video
  }

  data class EstimateRequest(
    val parts: List<PartToPlay>,
    val frame: PictureRatio,
    val from: ExportFrom,
    val look: VhsLook,
    val quality: ExportQuality,
    val text: OnScreenText,
    val leader: Boolean = false,
  )

  data class CopyRequest(
    val video: VideoRef,
    val heightPx: Int,
    val output: VideoRef,
  )

  val requests = mutableListOf<Request>()
  val copies = mutableListOf<CopyRequest>()
  val estimates = mutableListOf<EstimateRequest>()

  /**
   * Exports emit what a test sends instead of [script], and run until it cancels them.
   */
  var live: MutableSharedFlow<ExportProgress>? = null

  override fun export(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: ExportFrom,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
    watermark: Boolean,
    leader: Boolean,
    output: VideoRef,
  ): Flow<ExportProgress> {
    requests += Request(parts, frame, from, look, quality, text, output, watermark, leader)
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
    from: ExportFrom,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
    leader: Boolean,
  ): Long? {
    estimates += EstimateRequest(parts, frame, from, look, quality, text, leader)
    return estimate
  }

  var frameHeight: Int? = null

  override suspend fun frameHeight(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: ExportFrom,
    look: VhsLook,
  ): Int? = frameHeight

  /**
   * Stays null, as for a tape laid in a frame, until a test makes the copy one of a whole video.
   */
  var wholeVideoShortSide: Int? = null

  override suspend fun wholeVideoShortSide(
    parts: List<PartToPlay>,
    from: ExportFrom,
  ): Int? = wholeVideoShortSide

  /**
   * Sets the height the encoder writes whatever quality is asked for. Null for an encoder that cannot be asked.
   */
  var writtenHeight: Int? = null
  val heightsAsked = mutableListOf<ExportQuality>()
  val leadersAsked = mutableListOf<Boolean>()

  override suspend fun writtenHeight(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: ExportFrom,
    look: VhsLook,
    quality: ExportQuality,
    leader: Boolean,
  ): Int? {
    heightsAsked += quality
    leadersAsked += leader
    return writtenHeight
  }

  /**
   * Makes every copy one of a whole landscape 4K video, on a device whose encoder writes 4K.
   */
  fun holds4K() {
    frameHeight = ExportQuality.P2160.heightPx
    wholeVideoShortSide = ExportQuality.P2160.heightPx
    writtenHeight = ExportQuality.P2160.heightPx
  }
}
