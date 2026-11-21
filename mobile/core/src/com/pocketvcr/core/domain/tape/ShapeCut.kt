package com.pocketvcr.core.domain.tape

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.look.PictureRatio

/** How a tape's clips are cut to a ratio: a picture shape's, or the screen's while ZOOM is on. */
enum class ShapeCut {
  /** No clip is cut: there is no ratio, or a size is not known and the pictures sit in the ratio's frame with bars. */
  None,

  /** Each clip by aspect, as one video alone is: right when every part is the same size. */
  ByAspect,

  /** Each clip by a region of whole even pixels in the ratio, for parts that differ in size. */
  Exact,
}

/**
 * How the videos of a tape, of [sizes] in order (null where a size is not known), are cut to [ratio].
 * The player's layout and the ZOOM key both ask here, so the key is dead exactly when nothing is cut.
 *
 * Only parts of different sizes need the exact cut: filmstrip's ffmpeg backend (0.4.0, and 0.6.0
 * still) sizes a clip-scope crop so that clips that differ in size fail to join
 * (InvalidComposition). Parts that are all one size are cut by aspect, so a
 * tape of one looks as the video alone does, whether or not its size is known. With a size unknown, or too small to cut, no clip is
 * cut: a crop at the tape's scope fails on the same fault without a frame height to scale to
 * (`StampAndFrameRenderedTest`).
 */
fun shapeCut(
  ratio: PictureRatio?,
  sizes: List<IntSize?>,
): ShapeCut {
  if (ratio == null) return ShapeCut.None
  if (sizes.size <= 1) return ShapeCut.ByAspect
  val known = sizes.filterNotNull()
  return when {
    known.size != sizes.size -> ShapeCut.None
    known.toSet().size <= 1 -> ShapeCut.ByAspect
    known.all { cutUnits(it, ratio) >= 1 } -> ShapeCut.Exact
    else -> ShapeCut.None
  }
}

/**
 * How many times a picture of twice [ratio]'s sides fits whole in a [size] picture. An exact cut is
 * that many units a side, so a picture that holds none is too small to cut.
 */
fun cutUnits(
  size: IntSize,
  ratio: PictureRatio,
): Long = minOf(size.width / (2L * ratio.width), size.height / (2L * ratio.height))
