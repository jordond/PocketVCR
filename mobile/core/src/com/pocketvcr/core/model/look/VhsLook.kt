package com.pocketvcr.core.model.look

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
internal enum class TapeSpeed {
  SP,
  LP,
  EP,
}

@Immutable
@Serializable
internal data class VhsLook(
  // From 0, a fresh tape, to 1, a worn one.
  val wear: Float = DefaultWear,
  val tapeSpeed: TapeSpeed = TapeSpeed.SP,
  val tvGlass: Boolean = false,
  val tapeHiss: Boolean = true,
  // From -1 to 1. Centred, at 0, is clean, and either side adds a band of mistracked tape.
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
