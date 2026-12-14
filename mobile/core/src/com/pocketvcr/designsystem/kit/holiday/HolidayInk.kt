package com.pocketvcr.designsystem.kit.holiday

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Palette
import com.pocketvcr.designsystem.theme.Theme

// Below this the ground is a night one, and the snow takes paper so it does not glare.
private const val DarkGround = 0.2f

private val DayBulbs = listOf(Palette.magenta, Palette.yellow, Palette.lime, Palette.white, Palette.orange)

// Magenta and white would sink into the counter's pink, so white and teal take their places.
private val CounterBulbs = listOf(Palette.white, Palette.yellow, Palette.lime, Palette.teal, Palette.orange)

private val NightBulbs = listOf(Palette.magentaLight, Palette.yellow, Palette.lime, Palette.tealLight, Palette.orange)

/**
 * Holds the holiday print's colours on one ground. [snowEdge] is null where the snow dots go without an outline.
 */
@Immutable
internal class HolidayInk(
  val wire: Color,
  val bulbs: List<Color>,
  val snow: Color,
  val snowEdge: Color?,
)

/**
 * Picks the holiday print's colours for the ground it is drawn on: an ink wire and outline, white snow, and paper
 * snow with no dot outline on a night ground.
 */
@Composable
@ReadOnlyComposable
internal fun holidayInk(): HolidayInk {
  val colors = Theme.colors
  val dark = colors.ground.luminance() < DarkGround
  return when {
    dark -> HolidayInk(colors.shadow, NightBulbs, Palette.paper, snowEdge = null)
    Theme.ground == Ground.Counter -> HolidayInk(colors.shadow, CounterBulbs, Palette.white, colors.shadow)
    else -> HolidayInk(colors.shadow, DayBulbs, Palette.white, colors.shadow)
  }
}
