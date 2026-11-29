package com.pocketvcr.core.model.export

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap

@Immutable
internal sealed interface ExportPreview {
  class Framed(
    val text: OnScreenText,
    val image: ImageBitmap,
  ) : ExportPreview

  /**
   * The video's thumbnail, for a frame that cannot be rendered. It has no look and no text.
   */
  class Plain(
    val image: ImageBitmap,
  ) : ExportPreview
}
