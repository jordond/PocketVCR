package com.pocketvcr.feature.library.ui.grid

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.domain.library.DeviceVideo
import com.pocketvcr.ui.components.SleevePrint

/**
 * What the taping card was begun with: the sleeve's [print]. The Model keeps it, so a card drawn
 * again after a rotation has the same sleeve. The cells the pictures left are not kept, because
 * their bounds belong to the orientation they were read in.
 */
@Immutable
internal class TapingCard(
  val print: SleevePrint,
)

/**
 * What the taping card's sleeve is printed from. The Model reads it from the videos it lists and
 * not from a cell, since the cell of the first video picked may have been scrolled off the screen.
 */
@Immutable
internal data class TapingSleeve(
  /**
   * The first video of a new tape, which the tape is dated from and whose length the sleeve
   * says. Null when videos are added to a tape, whose sleeve is its own, and for a video the system
   * picker brought, which the grid does not list.
   */
  val first: DeviceVideo? = null,
  /**
   * The picture of [first], or the label picture of the tape the videos are added to. Null until
   * it is read, and when none can be made.
   */
  val picture: ImageBitmap? = null,
)
