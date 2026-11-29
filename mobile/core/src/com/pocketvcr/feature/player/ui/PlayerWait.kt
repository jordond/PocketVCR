package com.pocketvcr.feature.player.ui

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.tape.play.PlayWait

@Immutable
internal data class PlayerWait(
  val reason: Reason,
  val fraction: Float,
) {
  enum class Reason {
    // Only in iCloud, and being brought onto the device.
    Downloading,

    Copying,

    Waiting,
  }
}

internal fun PlayWait.toPlayerWait(): PlayerWait =
  when (this) {
    PlayWait.Waiting -> PlayerWait(PlayerWait.Reason.Waiting, fraction = 0f)
    is PlayWait.Downloading -> PlayerWait(PlayerWait.Reason.Downloading, fraction)
    is PlayWait.Copying -> PlayerWait(PlayerWait.Reason.Copying, fraction)
  }
