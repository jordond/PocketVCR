package com.pocketvcr.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals

private const val Gap = 18f
private const val CellMin = 160f
private const val CompactSide = 20f
private const val MediumSide = 24f
private const val ExpandedSide = 32f

/** The widths are in dp at a density of 1, with the side margin the theme gives a window of that width. */
class ShelfGridTest {
  private fun grid(side: Float) = ShelfGrid(side = side, gap = Gap, cellMin = CellMin)

  @Test
  fun columns_phone_isTwo() {
    assertEquals(2, grid(CompactSide).columns(411f))
  }

  @Test
  fun columns_narrowerThanTwoCells_isStillTwo() {
    assertEquals(2, grid(CompactSide).columns(280f))
  }

  @Test
  fun columns_mediumTablet_isFour() {
    assertEquals(4, grid(MediumSide).columns(820f))
  }

  @Test
  fun columns_unfoldedFoldable_isFour() {
    assertEquals(4, grid(ExpandedSide).columns(841f))
  }

  @Test
  fun columns_expandedTablet_isSix() {
    assertEquals(6, grid(ExpandedSide).columns(1280f))
  }

  @Test
  fun cellWidth_isNeverUnderTheMinimumOnceTwoFit() {
    val grid = grid(MediumSide)

    listOf(600f, 700f, 820f, 839f).forEach { width ->
      assertEquals(true, grid.cellWidth(width) >= CellMin, "at $width")
    }
  }

  @Test
  fun adaptiveColumns_pickerCells_followTheWindow() {
    assertEquals(3, adaptiveColumns(411f, CompactSide, gap = 16f, cellMin = 140f, fewest = 3))
    assertEquals(5, adaptiveColumns(820f, MediumSide, gap = 16f, cellMin = 140f, fewest = 3))
    assertEquals(7, adaptiveColumns(1280f, ExpandedSide, gap = 16f, cellMin = 140f, fewest = 3))
  }
}
