package com.pocketvcr.core.domain.tape.sleeve

import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId

internal interface TapeLabels {
  /**
   * Takes the picture from the first video when the label has none. Null when it cannot be made.
   */
  suspend fun picture(tape: Tape): ImageBitmap?

  /**
   * Takes the picture of tape [id] again from its first video, when the label's is of another video or of an earlier
   * start. The old picture stays until the new one is in place, and the work goes on when the caller goes away. Null
   * when there is no picture to show.
   */
  suspend fun update(id: TapeId): ImageBitmap?
}
