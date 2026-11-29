package com.pocketvcr.feature.player.ui.components

import androidx.compose.runtime.Immutable

/**
 * Read each value while drawing, so the arrival as the takeover's last step clears does not recompose the player.
 */
@Immutable
internal class PlayerArrival(
  /**
   * In shares of the distance that hides the television.
   */
  val televisionRaise: () -> Float = { 0f },
  val chromeAlpha: () -> Float = { 1f },
  val loadingBar: () -> Float? = { null },
) {
  companion object {
    val Settled = PlayerArrival()
  }
}
