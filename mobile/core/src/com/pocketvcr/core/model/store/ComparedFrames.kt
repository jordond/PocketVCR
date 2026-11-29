package com.pocketvcr.core.model.store

import androidx.compose.ui.graphics.ImageBitmap

internal class ComparedFrames(
  val house: ImageBitmap,
  val format: ImageBitmap,
  private val release: () -> Unit,
) {
  fun close() = release()
}
