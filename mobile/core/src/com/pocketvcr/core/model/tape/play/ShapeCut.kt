package com.pocketvcr.core.model.tape.play

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.look.PictureRatio

internal enum class ShapeCut {
  // No ratio, or a size is not known and the pictures sit in the ratio's frame with bars.
  None,

  // Each clip by aspect, as one video alone is. Right when every part is the same size.
  ByAspect,

  // Each clip by a region of whole even pixels in the ratio, for parts that differ in size.
  Exact,
}

/**
 * Picks the cut for parts of [sizes] in order, null where a size is not known. The player's layout and the
 * ZOOM key both ask here, so the key is dead exactly when nothing is cut.
 *
 * Only parts of different sizes need the exact cut: filmstrip's ffmpeg backend sizes a clip-scope crop so
 * that clips that differ in size fail to join (InvalidComposition). Parts all of one size are cut by aspect,
 * so a tape of one looks as the video alone does, whether or not its size is known. On a tape of several,
 * with a size unknown or too small to cut, no clip is cut: a crop at the tape's scope fails on the same fault
 * without a frame height to scale to (`StampAndFrameRenderedTest`).
 *
 * A part that is [zoomed] is cut to a smaller region than its neighbours, so parts of one size then
 * differ in what is cut from them and take the exact cut too.
 */
internal fun shapeCut(
  ratio: PictureRatio?,
  sizes: List<IntSize?>,
  zoomed: Boolean = false,
): ShapeCut {
  if (ratio == null) return ShapeCut.None
  if (sizes.size <= 1) return ShapeCut.ByAspect
  val known = sizes.filterNotNull()
  return when {
    known.size != sizes.size -> ShapeCut.None
    known.toSet().size <= 1 && !zoomed -> ShapeCut.ByAspect
    known.all { cutUnits(it, ratio) >= 1 } -> ShapeCut.Exact
    else -> ShapeCut.None
  }
}

/**
 * Counts how many times a picture of twice [ratio]'s sides fits whole in [size]. An exact cut is that many
 * units a side, so a picture that holds none is too small to cut.
 */
internal fun cutUnits(
  size: IntSize,
  ratio: PictureRatio,
): Long = minOf(size.width / (2L * ratio.width), size.height / (2L * ratio.height))
