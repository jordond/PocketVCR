package com.pocketvcr.ui.sleeve

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.tape.sleeve.LabelSticker
import com.pocketvcr.core.model.tape.sleeve.SleeveStyle
import com.pocketvcr.designsystem.kit.text.FittedText
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Palette
import com.pocketvcr.designsystem.theme.Theme
import org.jetbrains.compose.resources.stringResource

private const val StickerLines = 3

/**
 * Does not pop as a Sticker does, since it is printed and not news.
 */
@Composable
internal fun LabelStickerDot(
  sticker: LabelSticker,
  modifier: Modifier = Modifier,
) {
  val ink = sticker.ink
  val shape = Theme.shapes.circle
  Box(
    modifier =
      modifier
        .size(Theme.sizes.stickerSmall)
        .background(ink.fill, shape)
        .border(Theme.borders.regular, Palette.ink, shape)
        .padding(Theme.spacing.xxs),
    contentAlignment = Alignment.Center,
  ) {
    FittedText(
      text = stringResource(sticker.text),
      color = ink.ink,
      style = Theme.typography.stickerSmall,
      maxLines = StickerLines,
      round = true,
    )
  }
}

private class LabelStickerDotProvider : PreviewParameterProvider<SleeveStyle> {
  override val values = SleeveStyle.entries.asSequence().filter { LabelSticker.of(it).isNotEmpty() }
}

@Composable
private fun LabelStickerDotSamples(style: SleeveStyle) {
  Row(
    Modifier.padding(Theme.spacing.md),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
  ) {
    LabelSticker.of(style).forEach { LabelStickerDot(it) }
  }
}

@Preview
@Composable
private fun LabelStickerDotPreview(
  @PreviewParameter(LabelStickerDotProvider::class) style: SleeveStyle,
) {
  PreviewTheme(ground = Ground.Night, fillWindow = false) { LabelStickerDotSamples(style) }
}

@LargeTextPreview
@Composable
private fun LabelStickerDotLargeTextPreview() {
  PreviewTheme(ground = Ground.Till, fillWindow = false) {
    LabelStickerDotSamples(SleeveStyle.Horror)
  }
}
