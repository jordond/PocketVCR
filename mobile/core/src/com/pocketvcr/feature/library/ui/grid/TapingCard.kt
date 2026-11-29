package com.pocketvcr.feature.library.ui.grid

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.model.library.DeviceVideo
import com.pocketvcr.ui.sleeve.SleevePrint

/**
 * Keeps only the sleeve's [print] for a card drawn again after a rotation. The cells the pictures
 * left are not kept, because their bounds belong to the orientation they were read in.
 */
@Immutable
internal class TapingCard(
  val print: SleevePrint,
) {
  /**
   * Keeps a picture the sleeve has already, since the card shows it.
   */
  fun pictured(picture: ImageBitmap): TapingCard {
    if (print.picture != null) return this
    return TapingCard(print.copy(picture = picture))
  }
}

/**
 * Comes from the videos the Model lists and not from a cell, since the cell of the first video
 * picked may have been scrolled off the screen.
 */
@Immutable
internal data class TapingCardSleeve(
  /**
   * Dates the new tape and gives its length. Null when videos are added to a tape, whose sleeve is
   * its own, and for a video the system picker brought, which the grid does not list.
   */
  val first: DeviceVideo? = null,
  // The picture of first, or the label of the tape added to. Null until read, and when none can be made.
  val picture: ImageBitmap? = null,
)
