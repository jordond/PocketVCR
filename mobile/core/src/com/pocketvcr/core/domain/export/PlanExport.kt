package com.pocketvcr.core.domain.export

import com.pocketvcr.core.model.export.ExportEstimate
import com.pocketvcr.core.model.export.ExportQuality
import com.pocketvcr.core.model.export.ExportRequest
import com.pocketvcr.core.model.export.ExportTape
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapePart
import kotlinx.coroutines.flow.Flow

internal interface PlanExport {
  /**
   * Gives [stored] in the shape of its first video when its frame was still provisional, since the qualities, the
   * previews and the copy are all cut to the frame. Reads again now the videos that are gone.
   */
  suspend fun settle(stored: Tape): ExportTape

  /**
   * Up to the height of the tape's frame, and up to 1080p when that cannot be told. 4K is among them only for one
   * whole, unzoomed 4K video on a device whose encoder writes 4K, and never where the customer cannot have the card.
   */
  suspend fun qualities(
    tape: Tape,
    included: List<TapePart>,
    leader: Boolean,
  ): List<ExportQuality>

  /**
   * Estimates a copy of [included]: once with the parts as laid, and again with the bytes it is expected to take and
   * the space free.
   */
  fun estimate(
    tape: Tape,
    included: List<TapePart>,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
    leader: Boolean,
  ): Flow<ExportEstimate>

  /**
   * Null when there is nothing to copy.
   */
  suspend fun request(
    tape: Tape,
    included: List<TapePart>,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
    watermark: Boolean,
    leader: Boolean,
  ): ExportRequest?
}
