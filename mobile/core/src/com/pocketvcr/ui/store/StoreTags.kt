package com.pocketvcr.ui.store

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme

private const val PriceTilt = 3f

/**
 * Takes a [color] for a thing that is in the highlight.
 */
@Composable
internal fun PriceTag(
  text: String,
  modifier: Modifier = Modifier,
  color: Color = Theme.colors.highlight,
) {
  Tag(
    text = text,
    modifier = modifier,
    color = color,
    tiltDegrees = PriceTilt,
    outline = Theme.colors.shadow,
  )
}

@Composable
internal fun StandingTag(
  text: String,
  modifier: Modifier = Modifier,
) {
  Tag(
    text = text,
    modifier = modifier,
    color = Theme.colors.surface,
    outline = Theme.colors.shadow,
  )
}

private class PriceTagProvider : PreviewParameterProvider<Ground> {
  override val values = Ground.entries.asSequence()
}

private class StandingTagProvider : PreviewParameterProvider<Ground> {
  override val values = Ground.entries.asSequence()
}

@Preview
@Composable
private fun PriceTagPreview(
  @PreviewParameter(PriceTagProvider::class) ground: Ground,
) {
  PreviewTheme(ground = ground, fillWindow = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
      PriceTag("USD 4.99")
      PriceTag("USD 4.99", color = Theme.colors.surface)
    }
  }
}

@Preview
@Composable
private fun StandingTagPreview(
  @PreviewParameter(StandingTagProvider::class) ground: Ground,
) {
  PreviewTheme(ground = ground, fillWindow = false) {
    StandingTag("Yours")
  }
}

@LargeTextPreview
@Composable
private fun PriceTagLargeTextPreview() {
  PreviewTheme(ground = Ground.Till, fillWindow = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md)) {
      PriceTag("USD 149.99")
      StandingTag("In use")
    }
  }
}
