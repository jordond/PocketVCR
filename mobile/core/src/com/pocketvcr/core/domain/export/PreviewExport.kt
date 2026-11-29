package com.pocketvcr.core.domain.export

import com.pocketvcr.core.model.export.ExportPreview
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapePart
import kotlinx.coroutines.flow.Flow

internal interface PreviewExport {
  /**
   * Renders a picture of a copy of [included] for each of [texts], in that order, and the video's own thumbnail once
   * for a frame that cannot be rendered. The flow never completes of itself. The pictures are drawn from while it is
   * collected and let go of when it is cancelled, not before.
   */
  fun previews(
    tape: Tape,
    included: List<TapePart>,
    look: VhsLook,
    texts: List<OnScreenText>,
    watermark: Boolean,
  ): Flow<ExportPreview>
}
