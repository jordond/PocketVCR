package com.pocketvcr.designsystem.kit.foundation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme

/**
 * Print, never a control: marks an empty place where a thing will go, or a key that does nothing.
 */
internal fun Modifier.dashedOutline(
  width: Dp,
  color: Color,
  shape: Shape,
  dash: Dp,
  gap: Dp = dash,
): Modifier =
  drawWithContent {
    drawContent()
    val stroke =
      Stroke(width = width.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash.toPx(), gap.toPx())))
    drawOutline(shape.createOutline(size, layoutDirection, this), color, style = stroke)
  }

private class DashedOutlineGroundProvider : PreviewParameterProvider<Ground> {
  override val values = sequenceOf(Ground.Paper, Ground.Night, Ground.Aisle)
}

@Preview
@Composable
private fun DashedOutlinePreview(
  @PreviewParameter(DashedOutlineGroundProvider::class) ground: Ground,
) {
  PreviewTheme(ground, fillWindow = false) {
    Box(
      Modifier
        .size(Theme.sizes.sticker)
        .dashedOutline(Theme.borders.regular, Theme.colors.outline, Theme.shapes.md, Theme.sizes.dashLength),
    )
  }
}
