package app.bekindrewind.core.domain.look

import androidx.compose.runtime.Immutable

enum class TapeSpeed {
  SP,
  LP,
  EP,
}

enum class PictureShape {
  /** The video's own shape, fitted inside the television with bars. */
  Original,

  /** Cropped to fill a 4:3 television. */
  FourByThree,
}

/** How a tape looks, in playback and in an export alike. */
@Immutable
data class VhsLook(
  /** From 0, a fresh tape, to 1, a worn one. */
  val wear: Float = DefaultWear,
  val tapeSpeed: TapeSpeed = TapeSpeed.SP,
  val tvGlass: Boolean = true,
  /** From -1 to 1. Centred, at 0, is clean, and either side adds a band of mistracked tape. */
  val tracking: Float = CenteredTracking,
  val shape: PictureShape = PictureShape.Original,
  val seed: Int = DefaultSeed,
) {
  init {
    require(wear in 0f..1f) { "wear is $wear, outside 0 to 1" }
    require(tracking in -1f..1f) { "tracking is $tracking, outside -1 to 1" }
  }

  companion object {
    const val DefaultWear = 0.5f
    const val DefaultSeed = 1984
    const val CenteredTracking = 0f
  }
}
