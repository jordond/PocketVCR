package com.pocketvcr.core.model.tape.prepare

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.play.PartToPlay
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlin.time.Duration

/**
 * Holds a stored copy that was found, plays and is whole, and the [length] of the video it is of, which a
 * part played from it is fitted to.
 */
internal data class HeldCopy(
  val file: VideoRef,
  val size: IntSize,
  val length: Duration,
) {
  fun playing(part: TapePart): PartToPlay = PartToPlay.copy(part, file, size, length)
}
