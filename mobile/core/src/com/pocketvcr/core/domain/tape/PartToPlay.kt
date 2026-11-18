package com.pocketvcr.core.domain.tape

import androidx.compose.ui.unit.IntSize
import kotlin.time.Duration

/** The file a part is played from, which says whose picture size is the played one. */
sealed interface PlayedFile {
  /** The part's own video, so the size stored for it ([TapePart.displaySize]) is the played picture's. */
  data object Original : PlayedFile

  /**
   * A copy of the video: [TapePart.video] is the copy, and the stored size is the original's
   * and is not the copy's. [size] is the copy's when it is known, and is probed when it is not.
   */
  data class Copy(
    val size: IntSize?,
  ) : PlayedFile
}

/**
 * A part to play and what it is played from. There is no default, and the pair cannot be built
 * wrong: a copy is made from the original part and the copy's reference, which replaces the video.
 */
class PartToPlay private constructor(
  val part: TapePart,
  val file: PlayedFile,
) {
  companion object {
    fun original(part: TapePart): PartToPlay = PartToPlay(part, PlayedFile.Original)

    /**
     * [original] played from [copy], whose picture is [size] when that is known. The part is fitted
     * here to the [length] its video now measures, so the player, a copy of the tape and an
     * estimate all cut it the same.
     */
    fun copy(
      original: TapePart,
      copy: VideoRef,
      size: IntSize?,
      length: Duration,
    ): PartToPlay = PartToPlay(original.fitted(length).copy(video = copy), PlayedFile.Copy(size))
  }
}
