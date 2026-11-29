package com.pocketvcr.ui.hardware

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

private const val FootInset = 26f / 350f
private const val ScrewRadius = 0.2f

internal inline fun DrawScope.eachFoot(
  width: Float,
  draw: (left: Float) -> Unit,
) {
  draw(FootInset * size.width)
  draw((1f - FootInset) * size.width - width)
}

internal fun DrawScope.drawEars(
  ear: Float,
  color: Color,
  stroke: Float,
) {
  val radius = ear * ScrewRadius
  listOf(ear, size.width - ear).forEach { x ->
    drawLine(color, Offset(x, 0f), Offset(x, size.height), strokeWidth = stroke)
  }
  listOf(ear / 2, size.width - ear / 2).forEach { x ->
    listOf(ear + radius, size.height - ear - radius).forEach { y -> drawCircle(color, radius, Offset(x, y)) }
  }
}
