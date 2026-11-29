package com.pocketvcr.core.platform.media

import com.pocketvcr.core.model.export.ExportFrom
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.play.PartToPlay
import kotlin.time.Duration

internal interface ExportPreviewer {
  /**
   * Draws the frame at [at], in tape time, as [TapeExporter.export] would write it.
   */
  suspend fun frame(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: ExportFrom,
    look: VhsLook,
    text: OnScreenText,
    watermark: Boolean,
    at: Duration,
    heightPx: Int,
  ): ThumbnailOutcome
}
