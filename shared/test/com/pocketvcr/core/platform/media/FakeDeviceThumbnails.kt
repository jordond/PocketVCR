package com.pocketvcr.core.platform.media

import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.domain.library.DeviceVideoId

class FakeDeviceThumbnails(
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
