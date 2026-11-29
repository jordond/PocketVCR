package com.pocketvcr.feature.player.ui

import androidx.compose.ui.input.key.Key
import com.pocketvcr.ui.hardware.deck.TransportButton

/**
 * Gives null for a key that is not a shortcut. A dialog or a panel that is open has the focus and takes Esc itself.
 */
internal fun playerShortcut(
  key: Key,
  loaded: Boolean,
  fullscreen: Boolean,
  remoteOpen: Boolean,
): PlayerAction? =
  when (key) {
    Key.Spacebar -> {
      PlayerAction.Press(TransportButton.PlayPause).takeIf { loaded }
    }
    Key.DirectionLeft -> {
      PlayerAction.Press(TransportButton.Rewind).takeIf { loaded }
    }
    Key.DirectionRight -> {
      PlayerAction.Press(TransportButton.FastForward).takeIf { loaded }
    }
    Key.Z -> {
      PlayerAction.Zoom.takeIf { loaded && !fullscreen }
    }
    Key.Escape -> {
      when {
        fullscreen -> PlayerAction.Fullscreen(false)
        remoteOpen -> PlayerAction.Remote(false)
        else -> null
      }
    }
    else -> {
      null
    }
  }
