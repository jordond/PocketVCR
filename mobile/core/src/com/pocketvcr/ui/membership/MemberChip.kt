package com.pocketvcr.ui.membership

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme

/**
 * Marks a thing the card unlocks. It never stands without its control, so it has no description of its own: that
 * control says what is locked. Never tilt it.
 */
@Composable
internal fun MemberChip(modifier: Modifier = Modifier) {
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

private class MemberChipProvider : PreviewParameterProvider<Ground> {
  override val values = sequenceOf(Ground.Paper, Ground.Night, Ground.Aisle, Ground.Counter, Ground.Till)
}

@Preview
@Composable
private fun MemberChipPreview(
  @PreviewParameter(MemberChipProvider::class) ground: Ground,
) {
  PreviewTheme(ground = ground, fillWindow = false) {
    MemberChip()
  }
}
