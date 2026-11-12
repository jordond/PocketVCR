package app.bekindrewind.core.domain.export

import androidx.compose.runtime.Immutable
import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.media.ExportQuality
import app.bekindrewind.core.platform.media.MediaError
import app.bekindrewind.core.platform.media.OnScreenText
import kotlinx.coroutines.flow.StateFlow
import kotlin.time.Duration

/**
 * The one export the app is running. It belongs to the app and not to the export screen, because
 * an export goes on when the user leaves the screen.
 */
interface ExportSession {
  val state: StateFlow<ExportState>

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
