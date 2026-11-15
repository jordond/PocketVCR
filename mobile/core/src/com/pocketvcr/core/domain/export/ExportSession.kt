package com.pocketvcr.core.domain.export

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.media.ExportQuality
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.core.platform.media.OnScreenText
import kotlinx.coroutines.flow.StateFlow
import kotlin.time.Duration

/**
 * The one export the app is running. It belongs to the app and not to the export screen, because
 * an export goes on when the user leaves the screen.
 */
interface ExportSession {
  val state: StateFlow<ExportState>

  /** What the export in [state] was asked for. Null when no export was started. */
  val request: ExportRequest?

  /** Ignored while an export is [ExportState.Running]. */
  fun start(request: ExportRequest)

  /** Stops the export, deletes the partial file and goes back to [ExportState.Idle]. */
  fun cancel()

  /** Deletes the file of a finished or failed export and goes back to [ExportState.Idle]. */
  fun discard()
}

@Immutable
data class ExportRequest(
  val tape: TapeId,
  /** The file name, without its extension. */
  val name: String,
  val video: VideoRef,
  val look: VhsLook,
  val quality: ExportQuality,
  val text: OnScreenText,
  /** A guest's copy carries the watermark. */
  val watermark: Boolean,
)

@Immutable
sealed interface ExportState {
  data object Idle : ExportState

  data class Running(
    val tape: TapeId,
    val fraction: Float,
    val remaining: Duration?,
  ) : ExportState

  data class Finished(
    val tape: TapeId,
    val output: VideoRef,
    val name: String,
  ) : ExportState

  data class Failed(
    val tape: TapeId,
    val error: MediaError,
  ) : ExportState
}
