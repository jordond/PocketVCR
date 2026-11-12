package app.bekindrewind.core.platform.media

import androidx.compose.runtime.Immutable
import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.tape.VideoRef
import kotlinx.coroutines.flow.Flow
import kotlin.time.Duration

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

/** Writes a video with its [VhsLook] to a file in app cache, as H.264 and AAC in MP4. */
interface TapeExporter {
  /**
   * Exports while the flow is collected, ending in [ExportProgress.Finished] or
   * [ExportProgress.Failed]. Cancelling the collector cancels the export. A second export while
   * one runs fails with [MediaError.Busy].
   */
  fun export(
    video: VideoRef,
    look: VhsLook,
    quality: ExportQuality,
  ): Flow<ExportProgress>
}
