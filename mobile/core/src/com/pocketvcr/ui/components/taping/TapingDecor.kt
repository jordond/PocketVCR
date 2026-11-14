package com.pocketvcr.ui.components.taping

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val StarPoints = 5
private const val StarInnerRatio = 0.45f
private const val QuarterTurn = (PI / 2).toFloat()

internal fun starPath(
  center: Offset,
  radius: Float,
  points: Int = StarPoints,
  innerRatio: Float = StarInnerRatio,
): Path =
  Path().apply {
    val steps = points * 2
    for (step in 0 until steps) {
      val angle = step * PI.toFloat() / points - QuarterTurn
      val reach = if (step % 2 == 0) radius else radius * innerRatio
      val point = Offset(center.x + reach * cos(angle), center.y + reach * sin(angle))
      if (step == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
    }
    close()
  }

internal fun DrawScope.drawStar(
  center: Offset,
  radius: Float,
  fill: Color,
  outline: Color,
  outlineWidth: Float,
) {
  val path = starPath(center, radius)
  drawPath(path, fill)
  drawPath(path, outline, style = Stroke(outlineWidth))
}

@Immutable
internal data class PictureFrame(
  val rect: Rect,
  val alpha: Float,
)

internal fun DrawScope.drawPicture(
  image: ImageBitmap,
  frame: PictureFrame,
  outline: Color,
  outlineWidth: Float,
) {
  if (frame.alpha <= 0f || frame.rect.width <= 0f || frame.rect.height <= 0f) return
  val destinationAspect = frame.rect.width / frame.rect.height
  val sourceAspect = image.width.toFloat() / image.height
  val source =
    if (sourceAspect > destinationAspect) {
      IntSize((image.height * destinationAspect).roundToInt(), image.height)
    } else {
      IntSize(image.width, (image.width / destinationAspect).roundToInt())
    }
  drawImage(
    image = image,
    srcOffset = IntOffset((image.width - source.width) / 2, (image.height - source.height) / 2),
    srcSize = source,
    dstOffset = IntOffset(frame.rect.left.roundToInt(), frame.rect.top.roundToInt()),
    dstSize = IntSize(frame.rect.width.roundToInt(), frame.rect.height.roundToInt()),
    alpha = frame.alpha,
  )
  drawRect(
    color = outline.copy(alpha = frame.alpha),
    topLeft = frame.rect.topLeft,
    size = Size(frame.rect.width, frame.rect.height),
    style = Stroke(outlineWidth),
  )
}
