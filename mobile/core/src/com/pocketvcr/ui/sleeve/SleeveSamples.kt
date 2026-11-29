package com.pocketvcr.ui.sleeve

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import com.pocketvcr.core.model.tape.sleeve.SleeveStyle
import com.pocketvcr.designsystem.kit.foundation.ProvideGround
import com.pocketvcr.designsystem.kit.layout.ScrollingRow
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme

/**
 * Shows only that one sleeve with [only]. The row scrolls edge to edge through its parent's [gutter] where it is wider
 * than the screen. The sleeves are printed on paper whatever ground they are on.
 */
@Composable
internal fun SleeveSamples(
  style: SleeveStyle,
  name: String,
  secondLine: String,
  duration: String,
  picture: ImageBitmap?,
  modifier: Modifier = Modifier,
  only: SleeveColor? = null,
  gutter: Dp = Theme.spacing.screenSide,
) {
  val width = Theme.sizes.sleeveSample
  ProvideGround(Ground.Paper) {
    ScrollingRow(
      modifier = modifier.clearAndSetSemantics {},
      gutter = gutter,
      itemRoom = Theme.elevation.md,
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    ) {
      (only?.let(::listOf) ?: SleeveColor.entries).forEach { color ->
        PrintedSleeve(
          name = name,
          secondLine = secondLine,
          duration = duration,
          sleeveColor = color,
          modifier = Modifier.size(width, width * SleeveHeightForWidth),
          style = style,
          thumbnail =
            picture?.let {
              {
                Image(
                  bitmap = it,
                  contentDescription = null,
                  contentScale = ContentScale.Crop,
                )
              }
            },
        )
      }
    }
  }
}

private class PreviewSleeveSamples(
  val style: SleeveStyle,
  val only: SleeveColor? = null,
)

private class SleeveSamplesProvider : PreviewParameterProvider<PreviewSleeveSamples> {
  override val values =
    SleeveStyle.entries.asSequence().map { PreviewSleeveSamples(it) } +
      PreviewSleeveSamples(SleeveStyle.Horror, only = SleeveColor.Teal)
}

@Composable
private fun SleeveSamplesSample(samples: PreviewSleeveSamples) {
  SleeveSamples(
    style = samples.style,
    name = "Lake weekend",
    secondLine = "Jul 6, 2024",
    duration = "31 sec",
    picture = null,
    only = samples.only,
  )
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun SleeveSamplesPreview(
  @PreviewParameter(SleeveSamplesProvider::class) samples: PreviewSleeveSamples,
) {
  PreviewTheme(ground = Ground.Till, fillWindow = false) { SleeveSamplesSample(samples) }
}

@LargeTextPreview
@Composable
private fun SleeveSamplesLargeTextPreview() {
  PreviewTheme(ground = Ground.Till, fillWindow = false) {
    SleeveSamplesSample(PreviewSleeveSamples(SleeveStyle.Horror))
  }
}
