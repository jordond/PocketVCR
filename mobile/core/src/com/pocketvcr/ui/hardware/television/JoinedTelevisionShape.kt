package com.pocketvcr.ui.hardware.television

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/**
 * Squares the corners that meet the deck however far the set is onto its side. Lying wide those are its lower two, and
 * on its side its left edge is the lower one, so they are its two at the left, with the radius moving from the one
 * corner to the other over the turn. Reads the turn when drawn, so it does not recompose the set, and ignores the
 * layout direction, since the set turns the same way right to left.
 */
internal class JoinedTelevisionShape(
  private val round: CornerBasedShape,
  private val tip: TelevisionTip,
) : Shape {
  override fun createOutline(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
  ): Outline {
    val share = tip.share
    return round
      .copy(
        topStart = round.topStart.scaled(1f - share),
        bottomEnd = round.bottomEnd.scaled(share),
        bottomStart = ZeroCornerSize,
      ).createOutline(size, LayoutDirection.Ltr, density)
  }
}

private fun CornerSize.scaled(by: Float): CornerSize =
  when {
    by >= 1f -> this
    by <= 0f -> ZeroCornerSize
    else -> ScaledCorner(this, by)
  }

private data class ScaledCorner(
  val corner: CornerSize,
  val by: Float,
) : CornerSize {
  override fun toPx(
    shapeSize: Size,
    density: Density,
  ): Float = corner.toPx(shapeSize, density) * by
}
