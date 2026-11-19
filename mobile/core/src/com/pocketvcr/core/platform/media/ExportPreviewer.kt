package com.pocketvcr.core.platform.media

import com.pocketvcr.core.domain.export.OnScreenText
import com.pocketvcr.core.domain.export.PartSource
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.PartToPlay
import kotlin.time.Duration

/** Shows what an export will look like before it is made. */
interface ExportPreviewer {
  /**
   * The frame at [at], in tape time, as [TapeExporter.export] would write it from [parts] in
   * [frame]: with [look], [text] and the [watermark], in the picture shape of the look, scaled to
   * [heightPx] high.
   */
  suspend fun frame(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: PartSource,
    look: VhsLook,
    text: OnScreenText,
    watermark: Boolean,
    at: Duration,
    heightPx: Int,
  ): ThumbnailOutcome
}
