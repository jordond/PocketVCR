package com.pocketvcr.core.domain.export

import com.pocketvcr.core.model.export.ExportFrom
import com.pocketvcr.core.model.export.ExportInputsOutcome
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.play.PartToPlay

internal interface ExportInputs {
  /**
   * Gives the parts as an estimate or a preview lays them: from the stored copies that play when [from] is
   * [ExportFrom.Copies], and from the original of a video that has none, since nothing is made for a guess. Either way
   * each is fitted to its video as it now measures, read for a video with no copy when it is on the device, so the
   * guess is cut as the copy will be.
   */
  suspend fun found(
    parts: List<TapePart>,
    from: ExportFrom,
  ): List<PartToPlay>

  /**
   * Gives the parts a copy is made from. With [from] [ExportFrom.Copies] every video's copy is found by the video as it
   * is now and probed, and made through the prepare queue when it is missing, stale, cut short or does not play,
   * whatever the part's ready mark says, or waited for when the queue is already making it.
   *
   * [onMaking] is called with how far along the copies are, 0 to 1, and never with a smaller number than before. It is
   * not called while every copy so far was held. Once any part has reported, each part after it reports when it is
   * done, held or made, so the last one reports 1. Failed when a copy cannot be had, so no export starts. Each part is
   * fitted to its video as the copy's check measured it. A copy is made under the caller's own background cover, so
   * only the caller's Cancel stops it.
   */
  suspend fun made(
    tape: TapeId,
    parts: List<TapePart>,
    from: ExportFrom,
    onMaking: (fraction: Float) -> Unit,
  ): ExportInputsOutcome
}
