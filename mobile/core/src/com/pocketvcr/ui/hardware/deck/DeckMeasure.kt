package com.pocketvcr.ui.hardware.deck

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.ui.hardware.cassette.CassetteView

internal const val WideWellShare = 0.46f

internal const val CompactWellShare = 0.56f

@Composable
internal fun deckWidthForHeight(
  height: Dp,
  keyed: Boolean,
): Dp = ((height - deckFixedHeight(keyed)) * WellAspect + deckWellInset() * 2).coerceAtLeast(0.dp)

/**
 * Gives the part of a deck's height that does not grow with its width: everything but the well.
 */
@Composable
internal fun deckFixedHeight(keyed: Boolean): Dp {
  val density = LocalDensity.current
  val row =
    if (keyed) {
      Theme.sizes.deckKeyRow + Theme.elevation.sm
    } else {
      with(density) {
        Theme.typography.readout.lineHeight
          .toDp()
      } + Theme.spacing.xxs * 2
    }
  val brand =
    with(density) {
      Theme.typography.caption.lineHeight
        .toDp()
    }
  return deckWellInset() * 2 + Theme.spacing.xs * 2 + row + brand + Theme.sizes.deckFoot
}

@Composable
internal fun deckWellInset(): Dp = Theme.borders.regular + Theme.spacing.xs

/**
 * Gives the height of a deck of [width], all in pixels. A deck of [wideMin] or more is as tall as its well, which sits
 * beside its display and keys, and its [foot].
 */
internal fun deckHeightFor(
  width: Float,
  fixedHeight: Float,
  wellInset: Float,
  foot: Float = 0f,
  wideMin: Float = Float.POSITIVE_INFINITY,
  compact: Boolean = false,
): Float {
  val well = wellWidth(width, wellInset, wideMin, compact)
  return if (width >= wideMin) 2f * wellInset + foot + well / WellAspect else fixedHeight + well / WellAspect
}

private fun wellWidth(
  width: Float,
  wellInset: Float,
  wideMin: Float,
  compact: Boolean,
): Float =
  (width - 2f * wellInset).coerceAtLeast(0f) *
    when {
      width >= wideMin -> WideWellShare
      compact -> CompactWellShare
      else -> 1f
    }

/**
 * Gives where a cassette lies inside a deck of [width], in pixels.
 */
internal fun cassettePlaceInDeck(
  width: Float,
  wellInset: Float,
  wideMin: Float = Float.POSITIVE_INFINITY,
  compact: Boolean = false,
): Rect {
  val well = wellWidth(width, wellInset, wideMin, compact)
  val cassette = well * CassetteInWell
  return Rect(
    offset = Offset(wellInset + well * CassetteLeftInWell, wellInset + well / WellAspect * CassetteTopInWell),
    size = Size(cassette, cassette / CassetteView.Top.aspectRatio),
  )
}
