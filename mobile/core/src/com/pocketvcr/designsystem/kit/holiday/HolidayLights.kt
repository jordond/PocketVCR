package com.pocketvcr.designsystem.kit.holiday

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.LocalHoliday
import com.pocketvcr.designsystem.theme.Theme
import kotlin.math.ceil

// Shares of the garland's height: where the wire is pinned, how low a swag hangs and how high the next lifts.
private const val WireRest = 0.25f
private const val WireSag = 0.7f
private const val WireLift = -0.1f

// Where along a swag its two bulbs hang.
private val BulbPlaces = floatArrayOf(0.3f, 0.7f)

/**
 * Hangs a string of lights across the full width, the wire repeating so a wide window gets more bulbs, not
 * stretched ones. Draws nothing while the holiday theme is off. Put it at the top of a screen, behind its content.
 */
@Composable
internal fun HolidayLights(modifier: Modifier = Modifier) {
  if (!LocalHoliday.current) return
  val ink = holidayInk()
  val stroke = Theme.borders.regular
  val bulb = Theme.sizes.holidayBulb
  val pitch = Theme.sizes.holidayBulbPitch
  Spacer(
    modifier
      .fillMaxWidth()
      .height(Theme.sizes.holidayLights)
      .drawBehind { drawLights(ink, stroke, bulb, pitch) },
  )
}

private fun DrawScope.drawLights(
  ink: HolidayInk,
  stroke: Dp,
  bulb: DpSize,
  pitch: Dp,
) {
  val line = Stroke(stroke.toPx())
  val swag = pitch.toPx() * BulbPlaces.size
  val rest = size.height * WireRest
  val start = -swag / 4f
  val swags = ceil((size.width - start) / swag).toInt()
  val drop = { index: Int -> size.height * if (index % 2 == 0) WireSag else WireLift }

  val wire =
    Path().apply {
      moveTo(start, rest)
      repeat(swags) { index ->
        val left = start + index * swag
        quadraticTo(left + swag / 2f, drop(index), left + swag, rest)
      }
    }
  drawPath(wire, ink.wire, style = line)

  val width = bulb.width.toPx()
  val height = bulb.height.toPx()
  val corner = CornerRadius(width / 2f)
  var count = 0
  repeat(swags) { index ->
    val left = start + index * swag
    BulbPlaces.forEach { place ->
      // The control point sits at the swag's middle, so x runs straight with t and the wire's height is exact.
      val y = (1 - place) * (1 - place) * rest + 2 * place * (1 - place) * drop(index) + place * place * rest
      val topLeft = Offset(left + place * swag - width / 2f, y)
      val bulbSize = Size(width, height)
      drawRoundRect(ink.bulbs[count % ink.bulbs.size], topLeft, bulbSize, corner)
      drawRoundRect(ink.wire, topLeft, bulbSize, corner, style = line)
      count++
    }
  }
}

private class HolidayGroundProvider : PreviewParameterProvider<Ground> {
  override val values = sequenceOf(Ground.Aisle, Ground.Night, Ground.Counter)
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun HolidayLightsPreview(
  @PreviewParameter(HolidayGroundProvider::class) ground: Ground,
) {
  PreviewTheme(ground, fillWindow = false, holiday = true) { HolidayLights() }
}

@Preview(widthDp = PreviewSizes.ExpandedWidth)
@Composable
private fun HolidayLightsWidePreview() {
  PreviewTheme(Ground.Aisle, fillWindow = false, holiday = true) { HolidayLights() }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun HolidayLightsOffPreview() {
  PreviewTheme(Ground.Aisle, fillWindow = false, holiday = false) { HolidayLights() }
}
