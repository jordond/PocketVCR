package com.pocketvcr.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import com.pocketvcr.ui.theme.Theme

private const val FewestColumns = 2

/**
 * The theme's measures that the shelf lays its sleeves out with, in pixels. The taping overlay
 * sizes its sleeve from the same ones before the shelf is on the screen.
 */
@Immutable
internal data class ShelfGrid(
  val side: Float,
  val gap: Float,
  val cellMin: Float,
) {
  /** As many columns as fit in [width] with no cell narrower than [cellMin], and never fewer than two. */
  fun columns(width: Float): Int = adaptiveColumns(width, side, gap, cellMin, FewestColumns)

  /** The width of one cell of a shelf that is [width] wide. */
  fun cellWidth(width: Float): Float {
    val columns = columns(width)
    return ((width - 2f * side - gap * (columns - 1)) / columns).coerceAtLeast(0f)
  }
}

/**
 * How many columns of at least [cellMin] fit in [width], between margins of [side] and with [gap]
 * between them, and never fewer than [fewest].
 */
internal fun adaptiveColumns(
  width: Float,
  side: Float,
  gap: Float,
  cellMin: Float,
  fewest: Int,
): Int {
  if (cellMin + gap <= 0f) return fewest
  return ((width - 2f * side + gap) / (cellMin + gap)).toInt().coerceAtLeast(fewest)
}

@Composable
internal fun rememberShelfGrid(): ShelfGrid {
  val density = LocalDensity.current
  val side = Theme.spacing.screenSide
  val gap = Theme.spacing.sleeveGap
  val cellMin = Theme.sizes.shelfCellMin
  return remember(density, side, gap, cellMin) {
    with(density) { ShelfGrid(side.toPx(), gap.toPx(), cellMin.toPx()) }
  }
}
