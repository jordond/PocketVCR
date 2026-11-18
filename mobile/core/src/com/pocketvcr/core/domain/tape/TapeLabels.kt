package com.pocketvcr.core.domain.tape

import androidx.compose.ui.graphics.ImageBitmap

/** The picture on a tape's label, which is taken from its first video when the tape gets one and then kept. */
interface TapeLabels {
  /** The picture on [tape]'s label, taken from its first video first when it has none. Null when it cannot be made. */
  suspend fun picture(tape: Tape): ImageBitmap?

  /**
   * Takes the picture of tape [id] again from its first video, when the label's is of another
   * video or of an earlier start. The old picture stays until the new one is in place, and the
   * work goes on when the caller goes away. Null when there is no picture to show.
   */
  suspend fun update(id: TapeId): ImageBitmap?
}
