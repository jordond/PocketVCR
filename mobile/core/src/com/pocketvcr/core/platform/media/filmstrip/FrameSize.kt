package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.tape.CopyShortSidePx
import com.pocketvcr.core.domain.tape.CropCentre
import dev.jordond.filmstrip.geometry.NormalizedRect

/**
 * The size of a tape's fixed frame, in whole even pixels (as an encoder wants), which must not
 * depend on the order of its parts: as tall as the most any part needs to sit in the frame at its
 * own size, and never more than a copy's short side. The width is the even width nearest the
 * frame's ratio at that height, so the ratio is off by less than a pixel and the cut absorbs the
 * rest. Null when no part's size is known, and the frame is then left to the first part.
 *
 * A part wider than the frame is as wide as the frame, and one taller is as tall. A [cropped] part
 * has already been cut to the frame's shape. Each of [sizes] is the size of the file that is
 * played, which is a copy's when a copy is played.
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

/** The height a part needs, in whole pixels, rounded up. */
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

/** A region of a picture to keep: its offset and size, in whole pixels. */
internal class CutRegion(
  val left: Int,
  val top: Int,
  val size: IntSize,
) {
  /**
   * The region as filmstrip reads it, of the picture it was cut from, which is [of] pixels. A size
   * is the fraction of the picture truncated to pixels, so each is raised by a quarter of a pixel
   * to land on the whole size however the float rounds, except at the picture's edge, where the
   * whole picture is exactly 1.
   *
   * This exists for filmstrip's ffmpeg fault at the join and goes with the release that lifts it
   * (see [clipShape]): the whole of the slack and of this rect's care over rounding.
   */
  fun toRect(of: IntSize): NormalizedRect =
    NormalizedRect(
      left = left.toFloat() / of.width,
      top = top.toFloat() / of.height,
      right = minOf(1f, (left + size.width + CutSlack) / of.width),
      bottom = minOf(1f, (top + size.height + CutSlack) / of.height),
    )
}

private const val CutSlack = 0.25f

/**
 * The biggest region of a [size] picture that is exactly in [ratio], in even whole pixels, cut from
 * [at] of what the ratio leaves over (0 its left or top edge, 1 its right or bottom, 0.5 centred),
 * or null when the picture is too small to cut. The sides are a whole number of times twice the
 * ratio's, so that a canvas of the ratio made around the region is the region itself, whichever
 * clip the tape begins with, and the tape's frame is the same in every order.
 */
internal fun cutRegion(
  size: IntSize,
  ratio: PictureRatio,
  at: Float = CropCentre,
): CutRegion? {
  val unitWidth = 2L * ratio.width
  val unitHeight = 2L * ratio.height
  val units = minOf(size.width / unitWidth, size.height / unitHeight)
  if (units < 1) return null
  val width = unitWidth * units
  val height = unitHeight * units
  // Whole pixels leave a little over the other way too, and that stays centred: [at] moves the cut one way only.
  val wider = size.width.toLong() * ratio.height
  val taller = size.height.toLong() * ratio.width
  return CutRegion(
    left = ((size.width - width) * (if (wider > taller) at else CropCentre)).toInt() / 2 * 2,
    top = ((size.height - height) * (if (taller > wider) at else CropCentre)).toInt() / 2 * 2,
    size = IntSize(width.toInt(), height.toInt()),
  )
}
