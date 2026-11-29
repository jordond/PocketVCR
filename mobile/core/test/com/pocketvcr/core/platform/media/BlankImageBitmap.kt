package com.pocketvcr.core.platform.media

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.colorspace.ColorSpace
import androidx.compose.ui.graphics.colorspace.ColorSpaces

/**
 * A real image needs Skia's native library, which a JVM test does not load.
 */
internal class BlankImageBitmap : ImageBitmap {
  override val width: Int = 1
  override val height: Int = 1
  override val colorSpace: ColorSpace = ColorSpaces.Srgb
  override val hasAlpha: Boolean = false
  override val config: ImageBitmapConfig = ImageBitmapConfig.Argb8888

  override fun readPixels(
    buffer: IntArray,
    startX: Int,
    startY: Int,
    width: Int,
    height: Int,
    bufferOffset: Int,
    stride: Int,
  ) = Unit

  override fun prepareToDraw() = Unit
}
