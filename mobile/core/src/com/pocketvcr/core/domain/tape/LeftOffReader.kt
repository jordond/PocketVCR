package com.pocketvcr.core.domain.tape

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import kotlin.time.Duration
import kotlin.time.Instant

/** What can be read of a video that was left off, each null when it cannot be told. */
@Immutable
data class LeftOffFacts(
  val length: Duration?,
  val recordedAt: Instant?,
)

/**
 * What the dialog that names the videos left off shows of each: read when its row is shown, and
 * kept, so a row that scrolls back or a rotation does not read it again. The holder calls
 * [release] when it is done.
 */
interface LeftOffReader {
  suspend fun facts(video: VideoRef): LeftOffFacts

  /** The first frame of [video], [heightPx] high, or null when it cannot be read. */
  suspend fun picture(
    video: VideoRef,
    heightPx: Int,
  ): ImageBitmap?

  fun release()
}
