package com.pocketvcr.core.platform.media.pictures

import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapePart

internal class FakePartPictures(
  var picture: ImageBitmap? = null,
) : PartPictures {
  val made = mutableListOf<PartId>()
  val deleted = mutableListOf<PartId>()
  var spared: Set<PartId>? = null

  override suspend fun picture(part: TapePart): ImageBitmap? {
    made += part.id
    return picture
  }

  override suspend fun delete(part: PartId) {
    deleted += part
  }

  override suspend fun deleteAllExcept(parts: Set<PartId>) {
    spared = parts
  }
}
