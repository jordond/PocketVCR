package com.pocketvcr.core.model.export

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlin.time.Duration

@Immutable
internal sealed interface ExportState {
  data object Idle : ExportState

  /**
   * Sets [waiting] while the copy is held back by videos being made ready (their copies are needed, or another
   * is being made), so it has not begun. A prepare that is not an export's own does not wait for an export
   * that is waiting.
   */
  data class Running(
    val tape: TapeId,
    val fraction: Float,
    val remaining: Duration?,
    val waiting: Boolean = false,
  ) : ExportState

  data class Finished(
    val tape: TapeId,
    val output: VideoRef,
    val name: String,
    val bytes: Long? = null,
  ) : ExportState

  data class Failed(
    val tape: TapeId,
    val error: MediaError,
  ) : ExportState
}
