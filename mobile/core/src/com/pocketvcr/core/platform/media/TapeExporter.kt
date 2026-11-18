package com.pocketvcr.core.platform.media

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.export.PartSource
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.PartToPlay
import com.pocketvcr.core.domain.tape.VideoRef
import kotlinx.coroutines.flow.Flow
import kotlin.time.Duration
import kotlin.time.Instant

enum class ExportQuality(
  val heightPx: Int,
) {
  P480(480),
  P720(720),
  P1080(1080),
}

@Immutable
sealed interface ExportProgress {
  data object Started : ExportProgress

  /** A copy is queued behind an export that is running, and has not begun. */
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

/** What an export draws on the picture. Exports are clean by default. */
@Immutable
sealed interface OnScreenText {
  data object Off : OnScreenText

  /** PLAY and the tape counter, as the deck shows them. Drawn clean, after the VHS effect. */
  data object PlayAndCounter : OnScreenText

  /**
   * A camcorder date stamp on each video, part of the recording, so the VHS effect degrades it
   *. A video shows its own date where the composition knows it, and otherwise [undated]: the
   * day the tape was added, which is all a caller with one whole video has to give. The clock then
   * runs on from there through the video.
   */
  data class DateStamp(
    val undated: Instant,
  ) : OnScreenText
}

/** Writes a tape's videos back to back with its [VhsLook] to [TapeExporter.export]'s output, as H.264 and AAC in MP4. */
interface TapeExporter {
  /**
   * Exports to [output] while the flow is collected, ending in [ExportProgress.Finished] or
   * [ExportProgress.Failed]. Finished carries what was actually written: on the web that is a
   * `blob:` URL the caller owns, whatever [output] asked for. Cancelling the collector cancels the
   * export. A second export while one runs fails with [MediaError.Busy]. A [watermark] is drawn
   * over everything else.
   *
   * [parts] are laid, each from the files [from] says, as the player lays them, from their in points to their out points, each
   * from the file it came with, in [frame] and with the join at every video after the first. The
   * join is always whole, whatever the person's motion setting says. A copy being made waits it
   * out: the flow then sends [ExportProgress.Waiting] and begins when that copy is done. A part
   * that cannot be read fails the export before any file is written.
   */
  fun export(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: PartSource,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
    watermark: Boolean,
    output: VideoRef,
  ): Flow<ExportProgress>

  /**
   * Writes the whole of [video] to [output] in [CopyFormat], with no look and no trim, no taller
   * than [heightPx], for the deck to play in place of the video. It reports as
   * [export] does. It waits for an export that is running and does not fail with
   * [MediaError.Busy].
   */
  fun copy(
    video: VideoRef,
    heightPx: Int,
    output: VideoRef,
  ): Flow<ExportProgress>

  /** The largest size in bytes the export of [parts] is expected to take, or null when it cannot be told. */
  suspend fun estimate(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: PartSource,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
  ): Long?

  /**
   * The height in pixels of the picture the copy has: the tape's frame as the parts and the
   * [look]'s shape size it, which is as tall as the tallest video needs. No quality above it
   * adds anything. Null when it cannot be told.
   */
  suspend fun frameHeight(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: PartSource,
    look: VhsLook,
  ): Int?
}
