package com.pocketvcr.feature.deck.ui

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.tape.PlayWait

/** What the player waits for before the deck can take the tape, and how far it has got, from 0 to 1. */
@Immutable
internal data class PlayerWait(
  val reason: Reason,
  val fraction: Float,
) {
  enum class Reason {
    /** The video is only in iCloud and is being brought onto the device. */
    Downloading,

    /** The copy of a video is being made. */
    Copying,

    /** The copy waits behind other videos being made ready, or an export that is running. */
    Waiting,
  }
}

internal fun PlayWait.toPlayerWait(): PlayerWait =
  when (this) {
    PlayWait.Waiting -> PlayerWait(PlayerWait.Reason.Waiting, fraction = 0f)
    is PlayWait.Downloading -> PlayerWait(PlayerWait.Reason.Downloading, fraction)
    is PlayWait.Copying -> PlayerWait(PlayerWait.Reason.Copying, fraction)
  }
