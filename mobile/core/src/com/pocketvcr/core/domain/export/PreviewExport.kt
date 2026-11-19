package com.pocketvcr.core.domain.export

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapePart
import kotlinx.coroutines.flow.Flow

/** A picture of what a copy will look like. */
@Immutable
sealed interface ExportPreview {
  /** The copy's picture with [text] on it. */
  class Framed(
    val text: OnScreenText,
    val image: ImageBitmap,
  ) : ExportPreview

  /** The video's thumbnail, which stands in for a frame that cannot be rendered. It has no look and no text. */
  class Plain(
    val image: ImageBitmap,
  ) : ExportPreview
}

/** Renders the pictures the export screen shows of a copy before it is made. */
interface PreviewExport {
  /**
   * A picture of a copy of [included] for each of [texts], in that order, and the video's own
   * thumbnail once for a frame that cannot be rendered. The pictures are drawn from for as long as
   * the flow is collected, which never completes of itself: they are let go of when it is
   * cancelled, and not before.
   */
  fun previews(
    tape: Tape,
    included: List<TapePart>,
    look: VhsLook,
    texts: List<OnScreenText>,
    watermark: Boolean,
  ): Flow<ExportPreview>
}
