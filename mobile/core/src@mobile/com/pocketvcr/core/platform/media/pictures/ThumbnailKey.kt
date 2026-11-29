package com.pocketvcr.core.platform.media.pictures

import com.pocketvcr.core.model.library.DeviceVideoId

internal data class ThumbnailKey(
  val id: DeviceVideoId,
  val sizePx: Int,
)
