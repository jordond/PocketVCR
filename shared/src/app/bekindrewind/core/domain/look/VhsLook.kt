package app.bekindrewind.core.domain.look

import androidx.compose.runtime.Immutable

enum class TapeSpeed {
  SP,
  LP,
  EP,
}

/** How a tape looks, in playback and in an export alike. */
@Immutable
data class VhsLook(
  /** From 0, a fresh tape, to 1, a worn one. */
  val wear: Float = DefaultWear,
  val tapeSpeed: TapeSpeed = TapeSpeed.SP,
  val tvGlass: Boolean = true,
  val seed: Int = DefaultSeed,
) {
  init {
    require(wear in 0f..1f) { "wear is $wear, outside 0 to 1" }
  }

  companion object {
    const val DefaultWear = 0.5f
    const val DefaultSeed = 1984
  }
}
