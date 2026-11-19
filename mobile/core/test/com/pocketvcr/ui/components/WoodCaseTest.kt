package com.pocketvcr.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals

/** The widths are in dp at a density of 1, the width of the case: the window less 12 each side. */
class WoodCaseTest {
  private val case = WoodCase(outline = 3f, frame = 10f, inset = 6f, spine = 36f, gap = 4f)

  @Test
  fun spinesPerRow_phone_isEight() {
    assertEquals(8, case.spinesPerRow(366f))
  }

  @Test
  fun spinesPerRow_tablet_isMoreNotWider() {
    assertEquals(18, case.spinesPerRow(796f))
  }

  @Test
  fun spinesPerRow_tooNarrowForOne_isStillOne() {
    assertEquals(1, case.spinesPerRow(40f))
  }
}
