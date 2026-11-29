package com.pocketvcr.core.model.look

import kotlinx.serialization.Serializable

/**
 * A name is stored with a tape's look: never change one. [crop] is null for the shape that leaves the picture
 * alone.
 */
@Serializable
internal enum class PictureShape(
  val crop: PictureRatio?,
) {
  // The video's own shape, fitted inside the television with bars.
  Original(crop = null),

  FourByThree(PictureRatio(4, 3)),

  // A vertical video becomes a landscape one in it.
  Widescreen(PictureRatio(16, 9)),

  // The shapes clips are shared in. These and widescreen are fitted on the television with bars.
  Square(PictureRatio(1, 1)),
  Vertical(PictureRatio(9, 16)),
}
