package com.pocketvcr.core.platform.media

import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapePart
import kotlin.time.Duration

private const val LabelMomentFraction = 0.1

/**
 * Where in a part its pictures are taken: a tenth of the way in, because the first frame of a
 * video is often black. This is the moment in tape time, which is what [ExportPreviewer] takes.
 */
val TapePart.tapeLabelMoment: Duration
  get() = length * LabelMomentFraction

/** The same moment in the video's own time, which is what [VideoThumbnailer] and the stored pictures take. */
val TapePart.labelMoment: Duration
  get() = (from ?: Duration.ZERO) + tapeLabelMoment

/** The files of the pictures on tapes' labels, kept in the app's cache. */
interface LabelPictures {
  /** The stored picture of tape [tape], null when there is none. */
  suspend fun stored(tape: TapeId): ImageBitmap?

  /**
   * Takes a frame of [part] and stores it as the picture of tape [tape]. A picture is written
   * aside and put in place once it is whole, so one that fails or is cancelled leaves the old
   * one. Null when it cannot be made.
   */
  suspend fun make(
    tape: TapeId,
    part: TapePart,
  ): ImageBitmap?

  suspend fun delete(tape: TapeId)

  /** Deletes every stored picture that is not of one of [tapes]. */
  suspend fun deleteAllExcept(tapes: Set<TapeId>)
}
