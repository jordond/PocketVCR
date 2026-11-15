package com.pocketvcr.core.platform.media

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.look.VhsLook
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

  /** A camcorder date stamp of [at]. Part of the recording, so the VHS effect degrades it. */
  data class DateStamp(
    val at: Instant,
  ) : OnScreenText
}

/** Writes a video with its [VhsLook] to [TapeExporter.export]'s output, as H.264 and AAC in MP4. */
interface TapeExporter {
  /**
   * Exports to [output] while the flow is collected, ending in [ExportProgress.Finished] or
   * [ExportProgress.Failed]. Finished carries what was actually written: on the web that is a
   * `blob:` URL the caller owns, whatever [output] asked for. Cancelling the collector cancels the
   * export. A second export while one runs fails with [MediaError.Busy]. A [watermark] is drawn
   * over everything else.
   */
  fun export(
    video: VideoRef,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
    watermark: Boolean,
    output: VideoRef,
  ): Flow<ExportProgress>

  /**
   * Writes [video] to [output] with no look, no taller than [heightPx], for the deck to play in
   * place of a larger video. It reports as [export] does. It waits for an export that is
   * running and does not fail with [MediaError.Busy].
   */
  fun copy(
    video: VideoRef,
    heightPx: Int,
    output: VideoRef,
  ): Flow<ExportProgress>

  /** The largest size in bytes the export is expected to take, or null when it cannot be told. */
  suspend fun estimate(
    video: VideoRef,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
  ): Long?
}
