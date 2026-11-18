package com.pocketvcr.core.platform.media

import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.TapePart

/** The small picture of a video on a tape, for the tape's contents: one frame, kept in the app's cache. */
interface PartPictures {
  /** The stored picture of [part], made first when there is none. Null when it cannot be made. */
  suspend fun picture(part: TapePart): ImageBitmap?

  suspend fun delete(part: PartId)

  /** Deletes every stored picture that is not of one of [parts]. */
  suspend fun deleteAllExcept(parts: Set<PartId>)
}
