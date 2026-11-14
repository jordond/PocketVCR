package com.pocketvcr.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import com.pocketvcr.ui.theme.Theme

private const val NarrowColumns = 2
private const val MediumColumns = 3
private const val WideColumns = 4

/**
 * The theme's measures that the shelf lays its sleeves out with, in pixels. The taping overlay
 * sizes its sleeve from the same ones before the shelf is on the screen.
 */
@Immutable
internal data class ShelfGrid(
  val side: Float,
  val gap: Float,
  val threeColumns: Float,
  val fourColumns: Float,
) {
  fun columns(width: Float): Int =
    when {
      width >= fourColumns -> WideColumns
      width >= threeColumns -> MediumColumns
      else -> NarrowColumns
    }

  /** The width of one cell of a shelf that is [width] wide. */
  fun cellWidth(width: Float): Float {
    val columns = columns(width)
    return ((width - 2f * side - gap * (columns - 1)) / columns).coerceAtLeast(0f)
  }
}

@Composable
internal fun rememberShelfGrid(): ShelfGrid {
  val density = LocalDensity.current
  val side = Theme.spacing.screenSide
  val gap = Theme.spacing.sleeveGap
  val threeColumns = Theme.sizes.shelfThreeColumns
  val fourColumns = Theme.sizes.shelfFourColumns
  return remember(density, side, gap, threeColumns, fourColumns) {
    with(density) { ShelfGrid(side.toPx(), gap.toPx(), threeColumns.toPx(), fourColumns.toPx()) }
  }
}
