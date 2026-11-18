package com.pocketvcr.ui.kit

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.pocketvcr.ui.theme.Theme

/**
 * Fades the edge of a scrolled column into the ground wherever more lies past it, so a screen whose
 * last controls fall below the bottom shows that it scrolls. Read in the draw phase, so scrolling
 * does not recompose.
 */
@Composable
fun Modifier.scrollFade(state: ScrollState): Modifier {
  val ground = Theme.colors.ground
  val fade = Theme.sizes.scrollFade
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
