package com.pocketvcr.core.domain.look

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class TapeSpeed {
  SP,
  LP,
  EP,
}

/** A picture's width over its height, in whole numbers. */
@Immutable
data class PictureRatio(
  val width: Int,
  val height: Int,
) {
  val aspect: Float get() = width.toFloat() / height
}

/**
 * The names are stored with a tape's look, so they are permanent. [crop] is null for the shape
 * that leaves the picture alone.
 */
@Serializable
enum class PictureShape(
  val crop: PictureRatio?,
) {
  /** The video's own shape, fitted inside the television with bars. */
  Original(crop = null),

  /** Cropped to fill a 4:3 television. */
  FourByThree(PictureRatio(4, 3)),

  /** Cropped to a widescreen picture, which a vertical video becomes a landscape one in. */
  Widescreen(PictureRatio(16, 9)),

  /** Cropped to the shapes clips are shared in. These and widescreen are fitted on the television with bars. */
  Square(PictureRatio(1, 1)),
  Vertical(PictureRatio(9, 16)),
}

/**
 * The television's tube, lying wide and standing tall. ZOOM crops what is played to the one the set
 * is in. They are the screen's ratios and not picture shapes: [PictureShape]'s names are stored, and
 * no copy is ever cut to the screen.
 */
val WideTube = PictureRatio(4, 3)
val TallTube = PictureRatio(3, 4)

/** How a tape looks, in playback and in an export alike. */
@Immutable
@Serializable
data class VhsLook(
  /** From 0, a fresh tape, to 1, a worn one. */
  val wear: Float = DefaultWear,
  val tapeSpeed: TapeSpeed = TapeSpeed.SP,
  val tvGlass: Boolean = true,
  /** From -1 to 1. Centred, at 0, is clean, and either side adds a band of mistracked tape. */
  val tracking: Float = CenteredTracking,
  val shape: PictureShape = PictureShape.Original,
  val seed: Int = DefaultSeed,
  val format: TapeFormat = TapeFormat.Vhs,
) {
  init {
    require(wear in 0f..1f) { "wear is $wear, outside 0 to 1" }
    require(tracking in -1f..1f) { "tracking is $tracking, outside -1 to 1" }
  }

  companion object {
    const val DefaultWear = 0.7f
    const val DefaultSeed = 1984
    const val CenteredTracking = 0f
  }
}
