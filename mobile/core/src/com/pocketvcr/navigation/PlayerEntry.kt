package com.pocketvcr.navigation

import com.pocketvcr.core.model.tape.PartId
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal sealed interface PlayerEntry {
  @Serializable
  @SerialName("com.pocketvcr.ui.navigation.PlayerEntry.FromShelf")
  data object FromShelf : PlayerEntry

  /**
   * Winds to [part], as the trim screen puts the tape back after a video was trimmed from the player. A video
   * that does not play is left at the start.
   */
  @Serializable
  @SerialName("com.pocketvcr.ui.navigation.PlayerEntry.AtPart")
  data class AtPart(
    val part: PartId,
  ) : PlayerEntry
}
