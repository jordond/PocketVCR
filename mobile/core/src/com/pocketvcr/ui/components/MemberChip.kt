package com.pocketvcr.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.Icon
import com.pocketvcr.ui.theme.Theme
import com.pocketvcr.ui.theme.Ground as GroundKind

/**
 * The one mark for a thing the card unlocks. It is never tilted and never stands without the
 * control it belongs to, so it has no description of its own: that control says what is locked.
 * Its outline is the ground's shadow colour, which is ink on Paper and a deeper ink on Night.
 */
@Composable
fun MemberChip(modifier: Modifier = Modifier) {
  val shape = Theme.shapes.xs
  Box(
    modifier =
      modifier
        .size(Theme.sizes.memberChip)
        .background(Theme.colors.highlight, shape)
        .border(Theme.borders.thin, Theme.colors.shadow, shape),
    contentAlignment = Alignment.Center,
  ) {
    Icon(Icons.Card, tint = Theme.colors.onHighlight, size = Theme.sizes.memberChipGlyph)
  }
}

private class ChipGroundProvider : PreviewParameterProvider<GroundKind> {
  override val values = sequenceOf(GroundKind.Paper, GroundKind.Night)
}

@Preview
@Composable
private fun MemberChipPreview(
  @PreviewParameter(ChipGroundProvider::class) ground: GroundKind,
) {
  Theme {
    Ground(ground) {
      MemberChip(Modifier.padding(Theme.spacing.md))
    }
  }
}
