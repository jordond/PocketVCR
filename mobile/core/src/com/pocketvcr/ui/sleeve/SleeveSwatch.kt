package com.pocketvcr.ui.sleeve

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.tape.sleeve.SleeveStyle
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Palette
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.ui.hardware.cassette.accent

@Composable
internal fun SleeveSwatch(
  style: SleeveStyle,
  color: SleeveColor,
  name: String,
  description: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  price: String? = null,
) {
  val ink = style.ink(color)
  val shape = Theme.shapes.xs
  PackSwatch(
    name = name,
    description = description,
    selected = selected,
    onClick = onClick,
    modifier = modifier,
    price = price,
  ) {
    Column(
      modifier =
        Modifier
          .size(Theme.sizes.sleeveSwatch)
          .clip(shape)
          .background(ink?.body ?: Palette.white)
          .border(Theme.borders.regular, Theme.colors.outline, shape)
          .padding(bottom = Theme.spacing.lg),
      verticalArrangement = Arrangement.Bottom,
    ) {
      if (ink == null) {
        Box(Modifier.fillMaxWidth().height(Theme.spacing.xs).background(color.fill))
        Box(Modifier.fillMaxWidth().height(Theme.spacing.xxs).background(color.accent.fill))
      } else {
        Box(Modifier.fillMaxWidth().height(Theme.spacing.xs).drawBehind { drawSleeveBand(ink.band) })
        Box(Modifier.fillMaxWidth().height(Theme.spacing.xxs).background(ink.accent))
      }
    }
  }
}

private class SleeveSwatchProvider : PreviewParameterProvider<SleeveColor> {
  override val values = SleeveColor.entries.asSequence()
}

@Composable
private fun SleeveSwatchSamples(color: SleeveColor) {
  Row(
    Modifier.padding(Theme.spacing.md),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
  ) {
    SleeveStyle.entries.forEach { style ->
      SleeveSwatch(
        style = style,
        color = color,
        name = style.name,
        description = style.name,
        selected = style == SleeveStyle.Horror,
        onClick = {},
        price = "USD 0.99".takeIf { style.ordinal > 1 },
      )
    }
  }
}

@Preview
@Composable
private fun SleeveSwatchPreview(
  @PreviewParameter(SleeveSwatchProvider::class) color: SleeveColor,
) {
  PreviewTheme(ground = Ground.Night, fillWindow = false) { SleeveSwatchSamples(color) }
}

@LargeTextPreview
@Composable
private fun SleeveSwatchLargeTextPreview() {
  PreviewTheme(ground = Ground.Night, fillWindow = false) {
    SleeveSwatchSamples(SleeveColor.Magenta)
  }
}
