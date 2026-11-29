package com.pocketvcr.designsystem.window

import androidx.compose.ui.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WindowClassTest {
  @Test
  fun width_belowSixHundred_isCompact() {
    assertEquals(WindowWidth.Compact, WindowClass.of(599f, 900f).width)
  }

  @Test
  fun width_atSixHundred_isMedium() {
    assertEquals(WindowWidth.Medium, WindowClass.of(600f, 900f).width)
  }

  @Test
  fun width_belowEightHundredForty_isMedium() {
    assertEquals(WindowWidth.Medium, WindowClass.of(839f, 900f).width)
  }

  @Test
  fun width_atEightHundredForty_isExpanded() {
    assertEquals(WindowWidth.Expanded, WindowClass.of(840f, 900f).width)
  }

  @Test
  fun height_belowFourHundredEighty_isCompact() {
    assertTrue(WindowClass.of(900f, 479f).heightCompact)
    assertFalse(WindowClass.of(900f, 480f).heightCompact)
  }

  @Test
  fun phoneOnItsSide_isNeitherLargeNorTwoPane() {
    val window = WindowClass.of(900f, 400f)

    assertEquals(WindowWidth.Expanded, window.width)
    assertFalse(window.large)
    assertFalse(window.twoPane)
  }

  @Test
  fun mediumWindow_isLargeWithOnePane() {
    val window = WindowClass.of(820f, 1180f)

    assertTrue(window.large)
    assertFalse(window.twoPane)
  }

  @Test
  fun expandedWindow_isTwoPane() {
    assertTrue(WindowClass.of(1280f, 800f).twoPane)
  }

  @Test
  fun flatWindow_hasNoFold() {
    assertNull(WindowClass.of(841f, 701f, WindowPosture.Flat, Rect(0f, 340f, 841f, 360f)).fold)
  }

  @Test
  fun tabletopWindow_keepsItsFold() {
    val fold = Rect(0f, 340f, 841f, 360f)

    assertEquals(fold, WindowClass.of(841f, 701f, WindowPosture.Tabletop, fold).fold)
  }
}
