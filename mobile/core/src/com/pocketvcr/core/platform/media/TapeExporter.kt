package com.pocketvcr.core.platform.media

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.export.ExportFrom
import com.pocketvcr.core.model.export.ExportQuality
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.play.PartToPlay
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlinx.coroutines.flow.Flow
import kotlin.time.Duration

@Immutable
internal sealed interface ExportProgress {
  data object Started : ExportProgress

  data object Waiting : ExportProgress

  data class Running(
    val fraction: Float,
    val remaining: Duration?,
  ) : ExportProgress

  data class Finished(
    val output: VideoRef,
  ) : ExportProgress

  data class Failed(
    val error: MediaError,
  ) : ExportProgress
}

/**
 * Writes H.264 and AAC in MP4.
 */
internal interface TapeExporter {
  /**
   * Exports to [output] while collected, ending in [ExportProgress.Finished] with what was written (a
   * `blob:` URL the caller owns on the web) or [ExportProgress.Failed]. Cancelling the collector cancels
   * the export, and a second export while one runs fails with [MediaError.Busy].
   *
   * Lays [parts] from [from]'s files as the player does, in [frame], with [watermark] over everything and
   * the join always whole, after the tape leader when [leader] is on. While a copy is being made it sends
   * [ExportProgress.Waiting] and begins once that copy is done. A part that cannot be read fails the export
   * before any file is written.
   */
  fun export(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: ExportFrom,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
    watermark: Boolean,
    leader: Boolean,
    output: VideoRef,
  ): Flow<ExportProgress>

  /**
   * Writes the whole of [video] to [output], with no look and no trim, no taller than [heightPx], for the
   * deck to play in place of the video. Reports as [export] does, but waits for a running export instead
   * of failing with [MediaError.Busy].
   */
  fun copy(
    video: VideoRef,
    heightPx: Int,
    output: VideoRef,
  ): Flow<ExportProgress>

  /**
   * Gives the most bytes the export should take, or null when it cannot be told.
   */
  suspend fun estimate(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: ExportFrom,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
    leader: Boolean,
  ): Long?

  /**
   * As tall as the tallest video needs in the tape's frame, so no quality above it adds anything. For one whole
   * video, the height [look]'s shape leaves it.
   */
  suspend fun frameHeight(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: ExportFrom,
    look: VhsLook,
  ): Int?

  /**
   * Gives the shorter side of the one whole, unzoomed video a copy is made from. Null for anything else: a tape of
   * several, a trimmed or a zoomed video is laid in a frame no larger than 1080 on its short side, however tall
   * that frame is.
   */
  suspend fun wholeVideoShortSide(
    parts: List<PartToPlay>,
    from: ExportFrom,
  ): Int?

  /**
   * Gives the height this device's encoder would write a copy at [quality], or null when it cannot be told. An
   * encoder that cannot write [quality]'s height writes less, and rounds any height to its own alignment.
   */
  suspend fun writtenHeight(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: ExportFrom,
    look: VhsLook,
    quality: ExportQuality,
    leader: Boolean,
  ): Int?
}
