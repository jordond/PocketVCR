package com.pocketvcr.core.model.tape

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.IntSize

/**
 * Turns a video's picture by [quarters] quarter turns clockwise, 0 to 3, and then mirrors it left to
 * right when [mirrored]. Belongs to the video on this tape, as a trim does.
 */
@Immutable
internal data class PictureTurn(
  val quarters: Int = 0,
  val mirrored: Boolean = false,
) {
  init {
    require(quarters in 0..<QuartersInATurn) { "quarters is $quarters, outside 0 to 3" }
  }

  /**
   * True when the picture lies on its side, so its width and height change places.
   */
  val sideways: Boolean
    get() = quarters % 2 == 1

  /**
   * Turns the picture as it is seen a quarter turn clockwise. A mirrored picture is turned before it is
   * mirrored, so its stored turn runs the other way.
   */
  fun turned(): PictureTurn = copy(quarters = (quarters + if (mirrored) QuartersInATurn - 1 else 1) % QuartersInATurn)

  /**
   * Mirrors the picture as it is seen, left to right.
   */
  fun flipped(): PictureTurn = copy(mirrored = !mirrored)

  /**
   * Gives the size a picture of [size] is seen at.
   */
  fun of(size: IntSize): IntSize = if (sideways) IntSize(size.height, size.width) else size

  companion object {
    val None = PictureTurn()

    /**
     * Reads a stored turn, and takes any whole number of quarters as the turn it comes to.
     */
    fun stored(
      quarters: Int,
      mirrored: Boolean,
    ): PictureTurn = PictureTurn(quarters.mod(QuartersInATurn), mirrored)
  }
}

private const val QuartersInATurn = 4
