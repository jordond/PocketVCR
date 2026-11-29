package com.pocketvcr.core.model.tape

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.look.PictureRatio

internal val DefaultTapeFrame = PictureRatio(16, 9)

internal fun frameOf(size: IntSize?): PictureRatio? =
  size?.takeIf { it.width > 0 && it.height > 0 }?.let { PictureRatio(it.width, it.height) }
