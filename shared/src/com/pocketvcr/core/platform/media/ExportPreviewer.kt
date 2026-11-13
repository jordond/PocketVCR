package com.pocketvcr.core.platform.media

import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.VideoRef
import kotlin.time.Duration

/** Shows what an export will look like before it is made. */
interface ExportPreviewer {
  /**
   * The frame at [at] as [TapeExporter.export] would write it: with [look] and [text], in the
   * picture shape of the look, scaled to [heightPx] high.
   */
  suspend fun frame(
    video: VideoRef,
    look: VhsLook,
    text: OnScreenText,
    at: Duration,
    heightPx: Int,
  ): ThumbnailOutcome
}
