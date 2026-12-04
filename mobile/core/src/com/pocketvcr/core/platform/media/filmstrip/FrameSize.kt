package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.tape.video.CopyShortSidePx

/**
 * Sizes a tape's fixed frame in even whole pixels, as an encoder wants, the same in any order of parts:
 * as tall as the most any part needs at its own size, and never more than a copy's short side. The
 * width is the even width nearest the ratio, so the cut absorbs less than a pixel. Null when no part's
 * size is known, and the frame is then left to the first part.
 *
 * A part wider than the frame is as wide as it, one taller as tall. A [cropped] part is already cut to
 * the frame's shape. Each of [sizes] is the played file's, a copy's when a copy is played.
 */
internal fun frameSizeOf(
  frame: PictureRatio,
  sizes: List<IntSize>,
  cropped: Boolean,
): IntSize? {
  val needed =
    sizes
      .filter { it.width > 0 && it.height > 0 }
      .maxOfOrNull { size -> heightNeeded(size, frame, cropped) } ?: return null
  val cap =
    if (frame.width >= frame.height) {
      CopyShortSidePx.toLong()
    } else {
      CopyShortSidePx.toLong() * frame.height / frame.width
    }
  val height = maxOf(2L, minOf(needed + needed % 2, cap / 2 * 2))
  val width = maxOf(2L, (height * frame.width + frame.height) / (2L * frame.height) * 2)
  return IntSize(width.toInt(), height.toInt())
}

private fun heightNeeded(
  size: IntSize,
  frame: PictureRatio,
  cropped: Boolean,
): Long {
  val widerThanFrame = size.width.toLong() * frame.height >= size.height.toLong() * frame.width
  return if (widerThanFrame == cropped) {
    size.height.toLong()
  } else {
    (size.width.toLong() * frame.height + frame.width - 1) / frame.width
  }
}

/**
 * Gives the height a video shown at [shown] keeps once it is cut to [crop] by aspect: its own when the cut takes
 * from its sides or there is none, and what its width leaves when the cut takes from its top and bottom. Never
 * capped at a copy's short side, since one whole video is exported from its original.
 */
internal fun cutHeight(
  shown: IntSize,
  crop: PictureRatio?,
): Int {
  if (crop == null) return shown.height
  val widerThanCrop = shown.width.toLong() * crop.height >= shown.height.toLong() * crop.width
  return if (widerThanCrop) shown.height else (shown.width.toLong() * crop.height / crop.width).toInt()
}
