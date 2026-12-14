package com.pocketvcr.designsystem.kit.holiday

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.pocketvcr.designsystem.kit.layout.topBarInset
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
 * Sizes the string of lights: [Regular] on the shelf, [Tall] with larger bulbs on the player and in Settings.
 */
internal enum class HolidayLightsSize { Regular, Tall }

private val HolidayLightsSize.height: Dp
  @Composable @ReadOnlyComposable
  get() = if (this == HolidayLightsSize.Tall) Theme.sizes.holidayLightsTall else Theme.sizes.holidayLights

private val HolidayLightsSize.bulb: DpSize
  @Composable @ReadOnlyComposable
  get() = if (this == HolidayLightsSize.Tall) Theme.sizes.holidayBulbTall else Theme.sizes.holidayBulb

/**
 * Gives the room a header needs below the top inset so the lights of [size] do not run behind its title: what of
 * the lights the inset does not hold, and nothing while the holiday theme is off.
 */
@Composable
internal fun holidayLightsRoom(size: HolidayLightsSize = HolidayLightsSize.Regular): Dp {
  if (!LocalHoliday.current) return 0.dp
  return (size.height - topBarInset()).coerceAtLeast(0.dp)
}

/**
 * Hangs a string of lights across the full width, the wire repeating so a wide window gets more bulbs, not
 * stretched ones. Draws nothing while the holiday theme is off. Put it at the top of a screen, behind its content,
 * and pad the header by [holidayLightsRoom].
 */
@Composable
internal fun HolidayLights(
  modifier: Modifier = Modifier,
  size: HolidayLightsSize = HolidayLightsSize.Regular,
) {
  if (!LocalHoliday.current) return
  val ink = holidayInk()
  val stroke = Theme.borders.regular
  val bulb = size.bulb
  val pitch = Theme.sizes.holidayBulbPitch
  Spacer(
    modifier
      .fillMaxWidth()
      .height(size.height)
      .drawWithCache { lights(ink, stroke, bulb, pitch) },
  )
}

private class Bulb(
  val color: Color,
  val topLeft: Offset,
)

private fun CacheDrawScope.lights(
  ink: HolidayInk,
  stroke: Dp,
  bulb: DpSize,
  pitch: Dp,
): DrawResult {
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

  val bulbSize = Size(bulb.width.toPx(), bulb.height.toPx())
  val corner = CornerRadius(bulbSize.width / 2f)
  val bulbs =
    (0 until swags)
      .flatMap { index ->
        val left = start + index * swag
        BulbPlaces.map { place ->
          // The control point sits at the swag's middle, so x runs straight with t and the wire's height is exact.
          val y = (1 - place) * (1 - place) * rest + 2 * place * (1 - place) * drop(index) + place * place * rest
          Offset(left + place * swag - bulbSize.width / 2f, y)
        }
      }.mapIndexed { count, topLeft -> Bulb(ink.bulbs[count % ink.bulbs.size], topLeft) }

  return onDrawBehind {
    drawPath(wire, ink.wire, style = line)
    bulbs.forEach {
      drawRoundRect(it.color, it.topLeft, bulbSize, corner)
      drawRoundRect(ink.wire, it.topLeft, bulbSize, corner, style = line)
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

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun HolidayLightsTallPreview() {
  PreviewTheme(Ground.Night, fillWindow = false, holiday = true) { HolidayLights(size = HolidayLightsSize.Tall) }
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
