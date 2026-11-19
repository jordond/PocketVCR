package com.pocketvcr.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp

/**
 * A dashed line [width] wide round [shape], over what it is drawn on: [dash] on and [gap] off. It
 * marks an empty place where a thing will go, or a key that does nothing; it is print, never a
 * control (design-system.md section 4).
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
