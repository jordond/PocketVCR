package com.pocketvcr.ui.sleeve

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import com.pocketvcr.designsystem.theme.Theme

private const val FewestColumns = 2

/**
 * Holds the shelf's measures in pixels. The taping overlay sizes its sleeve from the same ones before the shelf is on
 * the screen.
 */
@Immutable
internal data class ShelfGrid(
  val side: Float,
  val gap: Float,
  val cellMin: Float,
) {
  fun columns(width: Float): Int = adaptiveColumns(width, side, gap, cellMin, FewestColumns)

  fun cellWidth(width: Float): Float {
    val columns = columns(width)
    return ((width - 2f * side - gap * (columns - 1)) / columns).coerceAtLeast(0f)
  }
}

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
