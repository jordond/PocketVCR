package com.pocketvcr.designsystem.kit.holiday

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pocketvcr.designsystem.kit.foundation.Surface
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.LocalHoliday
import com.pocketvcr.designsystem.theme.Theme

/**
 * Places a snow dot by its share of the width ([x]) and of the height ([y]), and sizes it by its share of the
 * largest dot, so the snow stays put from frame to frame and on every window.
 */
private class Dot(
  val x: Float,
  val y: Float,
  val share: Float,
)

/**
 * Bends a path to ([x], [y]) round the control point ([controlX], [controlY]), in the design's units.
 */
private class Curve(
  val controlX: Float,
  val controlY: Float,
  val x: Float,
  val y: Float,
)

private val Dots =
  listOf(
    Dot(0.036f, 0.244f, 1f),
    Dot(0.969f, 0.254f, 0.75f),
    Dot(0.487f, 0.275f, 0.75f),
    Dot(0.026f, 0.569f, 0.75f),
    Dot(0.472f, 0.498f, 1f),
    Dot(0.969f, 0.557f, 1f),
    Dot(0.477f, 0.818f, 0.75f),
    Dot(0.031f, 0.877f, 1f),
    Dot(0.974f, 0.853f, 0.75f),
    Dot(0.062f, 0.154f, 1f),
    Dot(0.933f, 0.142f, 0.75f),
    Dot(0.846f, 0.192f, 0.5f),
    Dot(0.308f, 0.114f, 0.5f),
    Dot(0.103f, 0.664f, 0.5f),
    Dot(0.897f, 0.687f, 0.5f),
  )

// The snowbank's hill, in the design's units: a 390 wide, 90 tall box.
private const val BankWidth = 390f
private const val BankLeft = -4f
private const val BankStartY = 34f
private val BankHill =
  listOf(
    Curve(60f, 6f, 130f, 24f),
    Curve(200f, 44f, 262f, 16f),
    Curve(330f, -2f, 394f, 22f),
  )

// The snow cap, in the design's units: a 136 wide, 22 tall box.
private const val CapWidth = 136f
private const val CapHeight = 22f
private const val CapStartX = 4f
private const val CapStartY = 16f
private val CapCurves =
  listOf(
    Curve(2f, 6f, 14f, 6f),
    Curve(22f, 0f, 34f, 6f),
    Curve(46f, 2f, 54f, 8f),
    Curve(66f, 0f, 80f, 7f),
    Curve(92f, 2f, 102f, 7f),
    Curve(116f, 0f, 126f, 7f),
    Curve(134f, 8f, 132f, 16f),
    Curve(120f, 22f, 110f, 16f),
    Curve(100f, 22f, 88f, 15f),
    Curve(76f, 22f, 64f, 15f),
    Curve(52f, 22f, 40f, 16f),
    Curve(28f, 22f, 18f, 16f),
    Curve(10f, 22f, 4f, 16f),
  )

/**
 * Scatters snow dots over the whole of its size at fixed places. Draws nothing while the holiday theme is off.
 * Put it first on a ground, behind everything.
 */
@Composable
internal fun SnowDots(modifier: Modifier = Modifier) {
  if (!LocalHoliday.current) return
  val ink = holidayInk()
  val largestDot = Theme.sizes.snowDot
  val edge = Theme.borders.thin
  Spacer(
    modifier.fillMaxSize().drawBehind {
      val largest = largestDot.toPx()
      val line = Stroke(edge.toPx())
      Dots.forEach { dot ->
        val center = Offset(dot.x * size.width, dot.y * size.height)
        val radius = largest * dot.share
        drawCircle(ink.snow, radius, center)
        ink.snowEdge?.let { drawCircle(it, radius, center, style = line) }
      }
    },
  )
}

/**
 * Banks snow along its bottom: a hill at the top of [Theme.sizes.snowbank] that stretches with the width and fills
 * down to the bottom of whatever height it is given. Draws nothing while the holiday theme is off.
 */
@Composable
internal fun Snowbank(modifier: Modifier = Modifier) {
  if (!LocalHoliday.current) return
  val ink = holidayInk()
  val stroke = Theme.borders.regular
  Spacer(
    modifier
      .fillMaxWidth()
      .heightIn(min = Theme.sizes.snowbank)
      .drawBehind {
        // Stretched across the width, but kept at the design's height: a unit of the hill's height is a dp.
        val scale = size.width / BankWidth
        val hill =
          Path().apply {
            moveTo(BankLeft * scale, BankStartY.dp.toPx())
            BankHill.forEach { curve ->
              quadraticTo(curve.controlX * scale, curve.controlY.dp.toPx(), curve.x * scale, curve.y.dp.toPx())
            }
            lineTo(size.width - BankLeft * scale, size.height + stroke.toPx())
            lineTo(BankLeft * scale, size.height + stroke.toPx())
            close()
          }
        drawPath(hill, ink.snow)
        drawPath(hill, ink.wire, style = Stroke(stroke.toPx()))
      },
  )
}

/**
 * Lays snow along the top edge of what it is drawn over, overhanging it by half of [Theme.sizes.snowCap]. Takes
 * no room: give it the size of the thing it caps, with `matchParentSize`, so that thing's measured size does not
 * change. [width] caps only that much from [start]; unspecified caps the full width. Draws nothing while the
 * holiday theme is off.
 */
@Composable
internal fun SnowCap(
  modifier: Modifier = Modifier,
  width: Dp = Dp.Unspecified,
  start: Dp = -Theme.borders.regular,
) {
  if (!LocalHoliday.current) return
  val ink = holidayInk()
  val stroke = Theme.borders.regular
  val height = Theme.sizes.snowCap
  Spacer(
    modifier.drawBehind {
      val left = start.toPx()
      val span = if (width == Dp.Unspecified) size.width - 2 * left else width.toPx()
      drawCap(ink, left, span, height.toPx(), stroke.toPx())
    },
  )
}

private fun DrawScope.drawCap(
  ink: HolidayInk,
  left: Float,
  span: Float,
  height: Float,
  stroke: Float,
) {
  val x = span / CapWidth
  val y = height / CapHeight
  val cap =
    Path().apply {
      moveTo(CapStartX * x, CapStartY * y)
      CapCurves.forEach { curve -> quadraticTo(curve.controlX * x, curve.controlY * y, curve.x * x, curve.y * y) }
      close()
    }
  translate(left, -height / 2f) {
    drawPath(cap, ink.snow)
    drawPath(cap, ink.wire, style = Stroke(stroke))
  }
}

private class SnowGroundProvider : PreviewParameterProvider<Ground> {
  override val values = sequenceOf(Ground.Aisle, Ground.Night)
}

@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.PhoneHeight)
@Composable
private fun SnowPreview(
  @PreviewParameter(SnowGroundProvider::class) ground: Ground,
) {
  PreviewTheme(ground, holiday = true) {
    Box(Modifier.fillMaxSize()) {
      SnowDots()
      Snowbank(Modifier.align(Alignment.BottomCenter))
    }
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun SnowCapPreview() {
  PreviewTheme(Ground.Aisle, fillWindow = false, holiday = true) {
    Box(Modifier.padding(Theme.spacing.md)) {
      Surface(Modifier.size(Theme.sizes.shelfCellMin)) {}
      SnowCap(Modifier.matchParentSize())
    }
  }
}
