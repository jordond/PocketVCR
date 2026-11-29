package com.pocketvcr.feature.player.ui

import androidx.compose.ui.input.key.Key
import com.pocketvcr.ui.hardware.deck.TransportButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PlayerShortcutsTest {
  private fun shortcut(
    key: Key,
    loaded: Boolean = true,
    fullscreen: Boolean = false,
    remoteOpen: Boolean = false,
  ) = playerShortcut(key, loaded, fullscreen, remoteOpen)

  @Test
  fun space_withATapeIn_playsAndPauses() {
    assertEquals(PlayerAction.Press(TransportButton.PlayPause), shortcut(Key.Spacebar))
  }

  @Test
  fun arrows_withATapeIn_wind() {
    assertEquals(PlayerAction.Press(TransportButton.Rewind), shortcut(Key.DirectionLeft))
    assertEquals(PlayerAction.Press(TransportButton.FastForward), shortcut(Key.DirectionRight))
  }

  @Test
  fun transportKeys_withNoTapeIn_doNothing() {
    assertNull(shortcut(Key.Spacebar, loaded = false))
    assertNull(shortcut(Key.DirectionLeft, loaded = false))
    assertNull(shortcut(Key.DirectionRight, loaded = false))
  }

  @Test
  fun z_withATapeIn_isTheZoomKey() {
    assertEquals(PlayerAction.Zoom, shortcut(Key.Z))
    assertEquals(PlayerAction.Zoom, shortcut(Key.Z, remoteOpen = true))
  }

  @Test
  fun z_withNoTapeInOrInFullscreen_doesNothing() {
    assertNull(shortcut(Key.Z, loaded = false))
    assertNull(shortcut(Key.Z, fullscreen = true))
  }

  @Test
  fun escape_inFullscreen_leavesIt() {
    assertEquals(PlayerAction.Fullscreen(false), shortcut(Key.Escape, fullscreen = true, remoteOpen = true))
  }

  @Test
  fun escape_withTheRemoteOut_putsItAway() {
    assertEquals(PlayerAction.Remote(false), shortcut(Key.Escape, remoteOpen = true))
  }

  @Test
  fun escape_withNothingToLeave_isLeftToTheSystem() {
    assertNull(shortcut(Key.Escape))
  }

  @Test
  fun otherKeys_areNotShortcuts() {
    assertNull(shortcut(Key.Enter))
    assertNull(shortcut(Key.Tab))
  }
}
