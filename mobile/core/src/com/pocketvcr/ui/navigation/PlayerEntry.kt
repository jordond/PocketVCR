package com.pocketvcr.ui.navigation

import com.pocketvcr.core.domain.tape.PartId
import kotlinx.serialization.Serializable

/** How a tape reaches the player. */
@Serializable
sealed interface PlayerEntry {
  @Serializable
  data object FromShelf : PlayerEntry

  /**
   * The tape goes in and winds to the video [part], as the trim screen puts it back after a video
   * was trimmed from the player. A video that does not play is left at the start.
   */
  @Serializable
  data class AtPart(
    val part: PartId,
  ) : PlayerEntry
}
