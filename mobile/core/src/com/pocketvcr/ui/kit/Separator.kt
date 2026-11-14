package com.pocketvcr.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import com.pocketvcr.ui.theme.Theme

@Composable
fun Separator(
  modifier: Modifier = Modifier,
  color: Color = Theme.colors.outline,
  thickness: Dp = Theme.borders.thin,
) {
  Box(modifier.fillMaxWidth().height(thickness).background(color))
}

@Preview
@Composable
private fun SeparatorPreview() {
  Theme {
    Box(Modifier.background(Theme.colors.ground).padding(Theme.spacing.md)) {
      Separator()
    }
  }
}
