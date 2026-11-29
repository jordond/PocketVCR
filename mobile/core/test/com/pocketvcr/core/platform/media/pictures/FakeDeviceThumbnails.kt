package com.pocketvcr.core.platform.media.pictures

import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.model.library.DeviceVideoId

internal class FakeDeviceThumbnails(
  var image: ImageBitmap? = null,
) : DeviceThumbnails {
  val requested = mutableListOf<Pair<DeviceVideoId, Int>>()

  override suspend fun thumbnail(
    id: DeviceVideoId,
    sizePx: Int,
  ): ImageBitmap? {
    requested += id to sizePx
    return image
  }
}
