package com.pocketvcr.designsystem.kit.layout

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme

@Composable
internal fun Modifier.scrollFade(state: ScrollState): Modifier {
  val ground = Theme.colors.ground
  val fade = Theme.sizes.scrollFade
  // Reads state in the draw phase, so scrolling does not recompose.
  return drawWithContent {
    drawContent()
    val height = fade.toPx().coerceAtMost(size.height / 2)
    if (state.canScrollBackward) {
      drawRect(
        Brush.verticalGradient(listOf(ground, Color.Transparent), startY = 0f, endY = height),
        size = Size(size.width, height),
      )
    }
    if (state.canScrollForward) {
      drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, ground), startY = size.height - height, endY = size.height),
        topLeft = Offset(0f, size.height - height),
        size = Size(size.width, height),
      )
    }
  }
}

private class ScrollFadeGroundProvider : PreviewParameterProvider<Ground> {
  override val values = sequenceOf(Ground.Paper, Ground.Night, Ground.Counter)
}

@Preview
@Composable
private fun ScrollFadePreview(
  @PreviewParameter(ScrollFadeGroundProvider::class) ground: Ground,
) {
  PreviewTheme(ground, fillWindow = false) {
    val state = rememberScrollState()
    Column(
      Modifier
        .height(Theme.sizes.illustrationMin)
        .scrollFade(state)
        .verticalScroll(state),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    ) {
      repeat(12) { Text("Lake weekend, part ${it + 1}") }
    }
  }
}
