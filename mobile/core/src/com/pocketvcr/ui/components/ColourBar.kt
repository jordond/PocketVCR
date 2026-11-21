package com.pocketvcr.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme

/** One stripe of a [ColourBar]: a sleeve colour and how much of the bar it takes. */
@Immutable
data class ColourStripe(
  val color: SleeveColor,
  val weight: Float,
)

/** The sleeve colours, in the order of the stripes on a blank tape's box, and how much of the bar each takes, from the start. */
val SleeveStripes: List<ColourStripe> =
  listOf(
    ColourStripe(SleeveColor.Magenta, 3f),
    ColourStripe(SleeveColor.Orange, 1f),
    ColourStripe(SleeveColor.Yellow, 1f),
    ColourStripe(SleeveColor.Lime, 1f),
    ColourStripe(SleeveColor.Teal, 2f),
    ColourStripe(SleeveColor.InkSoft, 1f),
  )

/**
 * The sleeve colours in one strip under the title of a screen on a colour ground. A stripe in the
 * colour of the ground would not show, so it is drawn in the surface colour. It says nothing, so
 * it has no semantics.
 */
@Composable
fun ColourBar(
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

private class ColourBarGroundProvider : PreviewParameterProvider<Ground> {
  override val values = sequenceOf(Ground.Counter, Ground.Aisle, Ground.Till)
}

@Preview
@Composable
private fun ColourBarPreview(
  @PreviewParameter(ColourBarGroundProvider::class) ground: Ground,
) {
  Theme {
    Ground(ground) {
      ColourBar(Modifier.padding(Theme.spacing.md))
    }
  }
}
