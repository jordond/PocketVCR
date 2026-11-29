package com.pocketvcr.core.platform.media.pictures

import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import kotlin.time.Duration

private const val LabelMomentFraction = 0.1

/**
 * A tenth of the way in, since a video's first frame is often black. In tape time, as [ExportPreviewer] takes.
 */
internal val TapePart.tapeLabelMoment: Duration
  get() = length * LabelMomentFraction

/**
 * In the video's own time, as [VideoThumbnailer] and the stored pictures take.
 */
internal val TapePart.labelMoment: Duration
  get() = (from ?: Duration.ZERO) + tapeLabelMoment

internal interface LabelPictures {
  suspend fun stored(tape: TapeId): ImageBitmap?

  /**
   * Written aside and put in place whole, so a failed or cancelled make leaves the old picture.
   */
  suspend fun make(
    tape: TapeId,
    part: TapePart,
  ): ImageBitmap?

  suspend fun delete(tape: TapeId)

  suspend fun deleteAllExcept(tapes: Set<TapeId>)
}
