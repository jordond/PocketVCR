package com.pocketvcr.ui.print

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme

@Immutable
internal data class ColourStripe(
  val color: SleeveColor,
  val weight: Float,
)

private val SleeveStripes: List<ColourStripe> =
  listOf(
    ColourStripe(SleeveColor.Magenta, 3f),
    ColourStripe(SleeveColor.Orange, 1f),
    ColourStripe(SleeveColor.Yellow, 1f),
    ColourStripe(SleeveColor.Lime, 1f),
    ColourStripe(SleeveColor.Teal, 2f),
    ColourStripe(SleeveColor.InkSoft, 1f),
  )

/**
 * Draws a stripe in the ground's own colour in the surface colour instead, as it would not show. It has no semantics:
 * it says nothing.
 */
@Composable
internal fun ColourBar(
  modifier: Modifier = Modifier,
  stripes: List<ColourStripe> = SleeveStripes,
) {
  val shape = Theme.shapes.xs
  val colors = Theme.colors
  Row(
    modifier
      .fillMaxWidth()
      .height(Theme.sizes.colourBar)
      .clip(shape)
      .border(Theme.borders.regular, colors.outline, shape),
  ) {
    stripes.forEach { stripe ->
      val fill = if (stripe.color.fill == colors.ground) colors.surface else stripe.color.fill
      Box(Modifier.weight(stripe.weight).fillMaxHeight().background(fill))
    }
  }
}

private class ColourBarProvider : PreviewParameterProvider<Ground> {
  override val values = sequenceOf(Ground.Counter, Ground.Aisle, Ground.Till)
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun ColourBarPreview(
  @PreviewParameter(ColourBarProvider::class) ground: Ground,
) {
  PreviewTheme(ground = ground, fillWindow = false) {
    ColourBar()
  }
}
