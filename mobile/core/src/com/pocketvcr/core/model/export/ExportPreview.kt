package com.pocketvcr.core.model.export

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap

/**
 * A picture of a copy. Whoever holds it closes it once nothing draws [image].
 */
@Immutable
internal sealed interface ExportPreview : AutoCloseable {
  val image: ImageBitmap

  class Framed(
    val text: OnScreenText,
    override val image: ImageBitmap,
    private val release: () -> Unit = {},
  ) : ExportPreview {
    override fun close() = release()
  }

  /**
   * The video's thumbnail, for a frame that cannot be rendered. It has no look and no text.
   */
  class Plain(
    override val image: ImageBitmap,
    private val release: () -> Unit = {},
  ) : ExportPreview {
    override fun close() = release()
  }
}
