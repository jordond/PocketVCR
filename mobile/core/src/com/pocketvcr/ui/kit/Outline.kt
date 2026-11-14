package com.pocketvcr.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import com.pocketvcr.ui.theme.Theme

/**
 * An outline drawn over its siblings. `Modifier.border` on the container is painted before the
 * children, so a child that fills the container would cover it.
 */
@Composable
internal fun BoxScope.OutlineOverlay(
  shape: Shape,
  color: Color = Theme.colors.outline,
  width: Dp = Theme.borders.regular,
) {
  Box(Modifier.matchParentSize().border(width, color, shape))
}

@Preview
@Composable
private fun OutlineOverlayPreview() {
  Theme {
    Box(Modifier.background(Theme.colors.ground).padding(Theme.spacing.md)) {
      Box(Modifier.size(Theme.sizes.sticker)) {
        Box(Modifier.matchParentSize().background(Theme.colors.highlight, Theme.shapes.md))
        OutlineOverlay(Theme.shapes.md)
      }
    }
  }
}
