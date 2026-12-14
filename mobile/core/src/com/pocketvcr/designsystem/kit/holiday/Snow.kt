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

// Each dot as its share of the width, its share of the height and its share of the largest dot, so the snow
// stays put from frame to frame and on every window.
private val Dots =
  floatArrayOf(
    0.036f,
    0.244f,
    1f,
    0.969f,
    0.254f,
    0.75f,
    0.487f,
    0.275f,
    0.75f,
    0.026f,
    0.569f,
    0.75f,
    0.472f,
    0.498f,
    1f,
    0.969f,
    0.557f,
    1f,
    0.477f,
    0.818f,
    0.75f,
    0.031f,
    0.877f,
    1f,
    0.974f,
    0.853f,
    0.75f,
    0.062f,
    0.154f,
    1f,
    0.933f,
    0.142f,
    0.75f,
    0.846f,
    0.192f,
    0.5f,
    0.308f,
    0.114f,
    0.5f,
    0.103f,
    0.664f,
    0.5f,
    0.897f,
    0.687f,
    0.5f,
  )
private const val DotFields = 3

// The snowbank's hill, in the design's units: a 390 wide, 90 tall box. Pairs of control and end points.
private const val BankWidth = 390f
private const val BankLeft = -4f
private const val BankStartY = 34f
private val BankHill =
  floatArrayOf(
    60f,
    6f,
    130f,
    24f,
    200f,
    44f,
    262f,
    16f,
    330f,
    -2f,
    394f,
    22f,
  )

// The snow cap, in the design's units: a 136 wide, 22 tall box. Pairs of control and end points.
private const val CapWidth = 136f
private const val CapHeight = 22f
private const val CapStartX = 4f
private const val CapStartY = 16f
private val CapCurves =
  floatArrayOf(
    2f,
    6f,
    14f,
    6f,
    22f,
    0f,
    34f,
    6f,
    46f,
    2f,
    54f,
    8f,
    66f,
    0f,
    80f,
    7f,
    92f,
    2f,
    102f,
    7f,
    116f,
    0f,
    126f,
    7f,
    134f,
    8f,
    132f,
    16f,
    120f,
    22f,
    110f,
    16f,
    100f,
    22f,
    88f,
    15f,
    76f,
    22f,
    64f,
    15f,
    52f,
    22f,
    40f,
    16f,
    28f,
    22f,
    18f,
    16f,
    10f,
    22f,
    4f,
    16f,
  )
private const val CurveFields = 4

/**
 * Scatters snow dots over the whole of its size at fixed places. Draws nothing while the holiday theme is off.
 * Put it first on a ground, behind everything.
 */
@Composable
internal fun SnowDots(modifier: Modifier = Modifier) {
  if (!LocalHoliday.current) return
  val ink = holidayInk()
  val dot = Theme.sizes.snowDot
  val edge = Theme.borders.thin
  Spacer(
    modifier.fillMaxSize().drawBehind {
      val largest = dot.toPx()
      val line = Stroke(edge.toPx())
      for (index in Dots.indices step DotFields) {
        val center = Offset(Dots[index] * size.width, Dots[index + 1] * size.height)
        val radius = largest * Dots[index + 2]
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
            for (index in BankHill.indices step CurveFields) {
              quadraticTo(
                BankHill[index] * scale,
                BankHill[index + 1].dp.toPx(),
                BankHill[index + 2] * scale,
                BankHill[index + 3].dp.toPx(),
              )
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
      for (index in CapCurves.indices step CurveFields) {
        quadraticTo(CapCurves[index] * x, CapCurves[index + 1] * y, CapCurves[index + 2] * x, CapCurves[index + 3] * y)
      }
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
