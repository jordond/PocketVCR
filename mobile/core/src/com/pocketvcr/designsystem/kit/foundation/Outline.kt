package com.pocketvcr.designsystem.kit.foundation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme

/**
 * Modifier.border on the container paints before the children, so a child that fills it would cover the border.
 */
@Composable
internal fun BoxScope.OutlineOverlay(
  shape: Shape,
  color: Color = Theme.colors.outline,
  width: Dp = Theme.borders.regular,
) {
  Box(Modifier.matchParentSize().border(width, color, shape))
}

private class OutlineGroundProvider : PreviewParameterProvider<Ground> {
  override val values = sequenceOf(Ground.Paper, Ground.Night, Ground.Till)
}

@Preview
@Composable
private fun OutlineOverlayPreview(
  @PreviewParameter(OutlineGroundProvider::class) ground: Ground,
) {
  PreviewTheme(ground, fillWindow = false) {
    Box(Modifier.size(Theme.sizes.sticker)) {
      Box(Modifier.matchParentSize().background(Theme.colors.highlight, Theme.shapes.md))
      OutlineOverlay(Theme.shapes.md)
    }
  }
}
