package com.pocketvcr.feature.library.ui.contents

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import com.pocketvcr.core.model.tape.CropCentre
import com.pocketvcr.core.model.tape.MostZoom
import com.pocketvcr.core.model.tape.NoZoom
import com.pocketvcr.core.model.tape.TapePart

/**
 * Holds how close a video's picture is cut and where the cut is taken from, as `TapePart` stores them, while
 * they are being changed on the screen.
 */
@Immutable
internal data class PictureCut(
  val zoom: Float = NoZoom,
  val at: Float = CropCentre,
  val across: Float = CropCentre,
) {
  /**
   * Gives the part of a picture that plays, in shares of its width and height. [picture] and [shape] are
   * width over height: the video's once turned, and the shape it is cut to.
   */
  fun region(
    picture: Float,
    shape: Float,
  ): Rect {
    val width = (if (picture > shape) shape / picture else 1f) / zoom
    val height = (if (picture > shape) 1f else picture / shape) / zoom
    val (x, y) = shares(picture, shape)
    val left = (1f - width) * x
    val top = (1f - height) * y
    return Rect(left, top, left + width, top + height)
  }

  /**
   * Moves the picture with a finger that moved [dx] and [dy], in shares of the width and height the
   * region is shown at. The cut moves the other way over the video and stops at its edges.
   */
  fun slid(
    dx: Float,
    dy: Float,
    picture: Float,
    shape: Float,
  ): PictureCut {
    val region = region(picture, shape)
    val (x, y) = shares(picture, shape)
    val movedX = moved(x, region.left - dx * region.width, region.width)
    val movedY = moved(y, region.top - dy * region.height, region.height)
    return if (alongWidth(picture, shape)) copy(at = movedX, across = movedY) else copy(at = movedY, across = movedX)
  }

  fun zoomedBy(factor: Float): PictureCut = copy(zoom = (zoom * factor).coerceIn(NoZoom, MostZoom))

  // `at` runs the way the shape leaves some of the picture over, and along the width of a picture already in the shape.
  private fun alongWidth(
    picture: Float,
    shape: Float,
  ) = picture >= shape

  private fun shares(
    picture: Float,
    shape: Float,
  ): Pair<Float, Float> = if (alongWidth(picture, shape)) at to across else across to at

  // A region as long as the picture has nowhere to go, and keeps the place it had.
  private fun moved(
    share: Float,
    start: Float,
    length: Float,
  ): Float = if (length >= Whole) share else (start / (1f - length)).coerceIn(0f, 1f)

  companion object {
    private const val Whole = 0.999f

    fun of(part: TapePart): PictureCut = PictureCut(part.zoom, part.cropAt, part.cropAcross)
  }
}
