package com.pocketvcr.core.domain.export

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapePart
import kotlinx.coroutines.flow.Flow

/** A tape as a copy of it would be made now: in its settled frame, and with the videos that are gone. */
@Immutable
data class ExportTape(
  val tape: Tape,
  /** The videos of [tape] that are gone from this phone. */
  val missing: Set<PartId>,
)

/** What a copy would take. [bytes] and [freeBytes] are null until they are told, and when they cannot be. */
@Immutable
data class ExportEstimate(
  /** The parts as the estimate laid them, each fitted to its video as it is now. */
  val laid: List<TapePart>,
  val bytes: Long? = null,
  val freeBytes: Long? = null,
)

/** What the export screen offers before a copy is started: the qualities, the estimate and the request. */
interface PlanExport {
  /**
   * [stored] in the shape of its first video when its frame was still provisional, since
   * the qualities, the previews and the copy are all cut to the frame, with the videos that are
   * gone read again now.
   */
  suspend fun settle(stored: Tape): ExportTape

  /** The qualities up to the height of the tape's frame. All of them when that cannot be told. */
  suspend fun qualities(
    tape: Tape,
    included: List<TapePart>,
  ): List<ExportQuality>

  /**
   * The estimate of a copy of [included]: once with the parts as laid, and again with the
   * bytes it is expected to take and the space free.
   */
  fun estimate(
    tape: Tape,
    included: List<TapePart>,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
  ): Flow<ExportEstimate>

  /** The copy of [included] as the [ExportSession] is asked for it. Null when there is nothing to copy. */
  fun request(
    tape: Tape,
    included: List<TapePart>,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
    watermark: Boolean,
  ): ExportRequest?
}
