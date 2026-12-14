package com.pocketvcr.designsystem.kit.holiday

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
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

/**
 * Draws a snowbank's hill in the design's units: a box [BankWidth] wide and [height] tall, from [startY] on its left
 * edge through [curves].
 */
private class Hill(
  val height: Float,
  val startY: Float,
  val curves: List<Curve>,
)

private const val BankWidth = 390f
private const val BankLeft = -4f

private val LowHill =
  Hill(
    height = 90f,
    startY = 34f,
    curves = listOf(Curve(60f, 6f, 130f, 24f), Curve(200f, 44f, 262f, 16f), Curve(330f, -2f, 394f, 22f)),
  )

private val HighHill =
  Hill(
    height = 120f,
    startY = 50f,
    curves = listOf(Curve(70f, 14f, 150f, 40f), Curve(220f, 62f, 290f, 30f), Curve(340f, 10f, 394f, 34f)),
  )

/**
 * Sizes the snowbank: [Low] on the shelf, [High] with its own deeper hill on the player.
 */
internal enum class SnowbankSize { Low, High }

private val SnowbankSize.hill: Hill
  get() = if (this == SnowbankSize.High) HighHill else LowHill

/**
 * Gives the height of the hill of [size]: the bank fills down from there to the bottom of whatever it is given.
 */
@Composable
@ReadOnlyComposable
internal fun snowbankHeight(size: SnowbankSize = SnowbankSize.Low): Dp =
  if (size == SnowbankSize.High) Theme.sizes.snowbankHigh else Theme.sizes.snowbank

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
 * Banks snow along its bottom: a hill in the top [snowbankHeight] of it that stretches with the width and fills
 * down to the bottom of whatever height it is given. Draws nothing while the holiday theme is off.
 */
@Composable
internal fun Snowbank(
  modifier: Modifier = Modifier,
  size: SnowbankSize = SnowbankSize.Low,
) {
  if (!LocalHoliday.current) return
  val ink = holidayInk()
  val stroke = Theme.borders.regular
  val tall = snowbankHeight(size)
  val hill = size.hill
  Spacer(
    modifier
      .fillMaxWidth()
      .heightIn(min = tall)
      .drawWithCache {
        // Stretched across the width, and scaled to the hill's height token down the height.
        val x = this.size.width / BankWidth
        val y = tall.toPx() / hill.height
        val line = Stroke(stroke.toPx())
        val bottom = this.size.height + line.width
        val path =
          Path().apply {
            moveTo(BankLeft * x, hill.startY * y)
            hill.curves.forEach { quadraticTo(it.controlX * x, it.controlY * y, it.x * x, it.y * y) }
            lineTo(this@drawWithCache.size.width - BankLeft * x, bottom)
            lineTo(BankLeft * x, bottom)
            close()
          }
        onDrawBehind {
          drawPath(path, ink.snow)
          drawPath(path, ink.wire, style = line)
        }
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
    modifier.drawWithCache {
      val left = start.toPx()
      val span = if (width == Dp.Unspecified) size.width - 2 * left else width.toPx()
      val tall = height.toPx()
      val x = span / CapWidth
      val y = tall / CapHeight
      val line = Stroke(stroke.toPx())
      val cap =
        Path().apply {
          moveTo(CapStartX * x, CapStartY * y)
          CapCurves.forEach { quadraticTo(it.controlX * x, it.controlY * y, it.x * x, it.y * y) }
          close()
        }
      onDrawBehind {
        translate(left, -tall / 2f) {
          drawPath(cap, ink.snow)
          drawPath(cap, ink.wire, style = line)
        }
      }
    },
  )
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
      Snowbank(
        Modifier.align(Alignment.BottomCenter),
        size = if (ground == Ground.Night) SnowbankSize.High else SnowbankSize.Low,
      )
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
