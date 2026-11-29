package com.pocketvcr.core.domain.tape.add

import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.model.tape.add.LeftOffFacts
import com.pocketvcr.core.model.tape.video.VideoRef

/**
 * Reads what the left-off dialog shows of each video when its row is shown, and keeps it, so a row that scrolls back
 * or a rotation does not read it again. The holder calls [release] when it is done.
 */
internal interface LeftOffReader {
  suspend fun facts(video: VideoRef): LeftOffFacts

  /**
   * Returns the first frame, [heightPx] high, or null when it cannot be read.
   */
  suspend fun picture(
    video: VideoRef,
    heightPx: Int,
  ): ImageBitmap?

  fun release()
}
