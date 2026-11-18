package com.pocketvcr.core.domain.export

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.media.ExportQuality
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.core.platform.media.OnScreenText
import kotlinx.coroutines.flow.StateFlow
import kotlin.time.Duration
import kotlin.time.Instant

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

/** The files a copy of a tape is made from. */
enum class PartSource {
  /** Each video itself: a tape of one whole video, as it has always been copied. */
  Originals,

  /** The prepared copies, so that the cut and the joins are the ones that were seen: a tape of several, or a trimmed one. */
  Copies,
}

/**
 * What a copy was asked for. It holds the tape's [parts] as they were when it was asked, trims
 * included, and not the tape: the copy outlives its screen, and the shelf can be edited
 * while it runs.
 */
@Immutable
data class ExportRequest(
  val tape: TapeId,
  /** The file name, without its extension. */
  val name: String,
  /** The tape's date, which the copy is dated with as its name says it. */
  val date: Instant,
  /** The videos that are in the copy, in order: a video that is gone has been left out. */
  val parts: List<TapePart>,
  /** The tape's frame. */
  val frame: PictureRatio,
  val source: PartSource,
  val look: VhsLook,
  val quality: ExportQuality,
  val text: OnScreenText,
  /** A guest's copy carries the watermark. */
  val watermark: Boolean,
)

@Immutable
sealed interface ExportState {
  data object Idle : ExportState

  /**
   * [waiting] while the copy is held back by videos being made ready (their copies are needed, or
   * another is being made), so it has not begun. A prepare that is not an export's own does not
   * wait for an export that is waiting.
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
    /** How large the copy came out, or null when that cannot be read. */
    val bytes: Long? = null,
  ) : ExportState

  data class Failed(
    val tape: TapeId,
    val error: MediaError,
  ) : ExportState
}
