package com.pocketvcr.core.domain.tape

import androidx.compose.ui.unit.IntSize
import kotlin.time.Duration

/**
 * A stored copy that was found, plays and is whole: the file, the picture size it plays at,
 * and the [length] of the video it is of, which a part played from it is fitted to.
 */
data class HeldCopy(
  val file: VideoRef,
  val size: IntSize,
  val length: Duration,
) {
  fun playing(part: TapePart): PartToPlay = PartToPlay.copy(part, file, size, length)
}
