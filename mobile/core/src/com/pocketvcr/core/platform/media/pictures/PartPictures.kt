package com.pocketvcr.core.platform.media.pictures

import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapePart

/**
 * One frame of a part's video, kept in the app's cache.
 */
internal interface PartPictures {
  /**
   * Made first when there is none. Null when it cannot be made.
   */
  suspend fun picture(part: TapePart): ImageBitmap?

  suspend fun delete(part: PartId)

  suspend fun deleteAllExcept(parts: Set<PartId>)
}
