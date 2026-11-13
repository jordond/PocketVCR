package app.bekindrewind.feature.deck.ui

import androidx.compose.runtime.Immutable

/** What the player waits for before the deck can take the tape, and how far it has got, from 0 to 1. */
@Immutable
internal data class PlayerWait(
  val reason: Reason,
  val fraction: Float,
) {
  enum class Reason {
    /** The video is only in iCloud and is being brought onto the device. */
    Downloading,

    /** The 1080p copy of a larger video is being made. */
    Copying,
  }
}
