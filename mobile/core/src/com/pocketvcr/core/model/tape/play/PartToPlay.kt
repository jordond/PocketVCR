package com.pocketvcr.core.model.tape.play

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.fitted
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlin.time.Duration

internal sealed interface PlayedFile {
  /**
   * The size stored for the part ([TapePart.displaySize]) is the played picture's.
   */
  data object Original : PlayedFile

  /**
   * Makes [TapePart.video] the copy, while the stored size stays the original's. [size] is the copy's when
   * it is known, and is probed when it is not.
   */
  data class Copy(
    val size: IntSize?,
  ) : PlayedFile
}

/**
 * Has no default and cannot be built wrong: a copy is made from the original part and the copy's reference,
 * which replaces the video.
 */
@ConsistentCopyVisibility
internal data class PartToPlay private constructor(
  val part: TapePart,
  val file: PlayedFile,
) {
  // The part holds the video's ref, which may be a path, and a log must never name one.
  override fun toString(): String = "PartToPlay(part=${part.id.value}, file=$file)"

  companion object {
    fun original(part: TapePart): PartToPlay = PartToPlay(part, PlayedFile.Original)

    /**
     * Plays [original] from [copy], whose picture is [size] when known. Fits the part here to the [length]
     * its video now measures, so the player, a copy of the tape and an estimate all cut it the same.
     */
    fun copy(
      original: TapePart,
      copy: VideoRef,
      size: IntSize?,
      length: Duration,
    ): PartToPlay = PartToPlay(original.fitted(length).copy(video = copy), PlayedFile.Copy(size))
  }
}
