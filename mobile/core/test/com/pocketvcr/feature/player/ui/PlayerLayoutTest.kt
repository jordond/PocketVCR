package com.pocketvcr.feature.player.ui

import androidx.compose.ui.geometry.Rect
import com.pocketvcr.designsystem.window.WindowClass
import com.pocketvcr.designsystem.window.WindowPosture
import kotlin.test.Test
import kotlin.test.assertEquals

class PlayerLayoutTest {
  private fun layout(
    width: Float,
    height: Float,
    fullscreen: Boolean = false,
    posture: WindowPosture = WindowPosture.Flat,
  ) = playerLayout(
    fullscreen = fullscreen,
    window = WindowClass.of(width, height, posture, Rect(0f, height / 2f - 8f, width, height / 2f + 8f)),
    widerThanTall = width > height,
  )

  @Test
  fun phone_isPortrait() {
    assertEquals(PlayerLayout.Portrait, layout(411f, 890f))
  }

  @Test
  fun phoneOnItsSide_isLandscape() {
    assertEquals(PlayerLayout.Landscape, layout(890f, 411f))
  }

  @Test
  fun mediumWindowTallerThanWide_isMedium() {
    assertEquals(PlayerLayout.Medium, layout(820f, 1180f))
  }

  @Test
  fun mediumWindowWiderThanTall_isLandscape() {
    assertEquals(PlayerLayout.Landscape, layout(700f, 500f))
  }

  @Test
  fun expandedWindow_isTwoPane() {
    assertEquals(PlayerLayout.TwoPane, layout(1280f, 800f))
  }

  @Test
  fun expandedWindowTallerThanWide_hasTheTelevisionOverTheDeck() {
    assertEquals(PlayerLayout.Medium, layout(1024f, 1366f))
    assertEquals(PlayerLayout.Medium, layout(851f, 883f))
  }

  @Test
  fun halfOpenWithTheFoldUprightInATallWindow_keepsAPaneOnEachSideOfIt() {
    assertEquals(PlayerLayout.TwoPane, layout(851f, 883f, posture = WindowPosture.Book))
  }

  @Test
  fun tabletScreenSplitToPhoneWidth_isPortrait() {
    assertEquals(PlayerLayout.Portrait, layout(400f, 800f))
  }

  @Test
  fun halfOpenWithTheFoldAcross_isTabletop() {
    assertEquals(PlayerLayout.Tabletop, layout(841f, 701f, posture = WindowPosture.Tabletop))
  }

  @Test
  fun halfOpenWithTheFoldUpright_keepsTheFlatLayout() {
    assertEquals(PlayerLayout.TwoPane, layout(841f, 701f, posture = WindowPosture.Book))
  }

  @Test
  fun fullscreen_winsOverEveryWindow() {
    assertEquals(PlayerLayout.Fullscreen, layout(841f, 701f, fullscreen = true, posture = WindowPosture.Tabletop))
    assertEquals(PlayerLayout.Fullscreen, layout(411f, 890f, fullscreen = true))
  }
}
