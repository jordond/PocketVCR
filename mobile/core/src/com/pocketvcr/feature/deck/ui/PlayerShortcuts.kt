package com.pocketvcr.feature.deck.ui

import androidx.compose.ui.input.key.Key
import com.pocketvcr.ui.components.TransportButton

/**
 * What a key of a hardware keyboard does in the player, or null for a key that is not a shortcut
 * there. Space plays and pauses and the arrows wind, as the deck's keys do, once a tape is
 * [loaded]. Z is the ZOOM key, which fullscreen has none of. Esc leaves [fullscreen], and puts the
 * remote away when it is [remoteOpen]. A dialog or a panel that is open has the focus and takes Esc
 * itself.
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
