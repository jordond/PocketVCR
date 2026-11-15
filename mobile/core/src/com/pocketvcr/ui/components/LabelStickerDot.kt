package com.pocketvcr.ui.components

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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.core.domain.tape.LabelSticker
import com.pocketvcr.core.domain.tape.SleeveStyle
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.Palette
import com.pocketvcr.ui.theme.Theme

private const val StickerLines = 3

/**
 * A label sticker from a sleeve pack: a round sticker in its genre's colours with a few words on
 * it. It is as wide as a small `Sticker` and does not pop, since it is printed and not news.
 */
@Composable
fun LabelStickerDot(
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
    Text(
      text = sticker.text,
      color = ink.ink,
      style = Theme.typography.stickerSmall,
      textAlign = TextAlign.Center,
      overflow = TextOverflow.Clip,
      maxLines = StickerLines,
    )
  }
}

@Preview
@Composable
private fun LabelStickerDotPreview() {
  Theme {
    Row(
      Modifier.background(Theme.colors.ground).padding(Theme.spacing.md),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
      LabelSticker.of(SleeveStyle.Horror).forEach { LabelStickerDot(it) }
    }
  }
}
