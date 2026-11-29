package com.pocketvcr.feature.library.ui.grid

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.model.library.DeviceVideoId
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.feature.library.ui.grid.components.LeftOffRows

/**
 * Reads as each cell or row comes into view. The thumbnail size is in pixels.
 */
@Immutable
internal class GridReaders(
  val thumbnail: suspend (DeviceVideoId, Int) -> ImageBitmap?,
  val inCloud: suspend (VideoRef) -> Boolean,
  val leftOff: LeftOffRows,
)
