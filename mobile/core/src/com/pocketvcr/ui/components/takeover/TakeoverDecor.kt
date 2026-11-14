package com.pocketvcr.ui.components.takeover

import androidx.compose.ui.geometry.Offset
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

private class StarSpec(
  val offset: Offset,
  val radiusFraction: Float,
)

private val StarSpecs =
  listOf(
    StarSpec(Offset(-0.4f, -0.38f), 0.085f),
    StarSpec(Offset(0.42f, 0.41f), 0.06f),
  )

internal fun DrawScope.drawStars(
  choreography: TakeoverChoreography,
  stage: TakeoverStage,
  progress: Float,
  fills: List<Color>,
  outline: Color,
  outlineWidth: Float,
) {
  val geometry = choreography.geometry
  StarSpecs.forEachIndexed { index, spec ->
    val scale = choreography.starScale(index, stage, progress)
    if (scale > 0f) {
      drawStar(
        center = geometry.restCenter + spec.offset * geometry.cassetteWidth,
        radius = spec.radiusFraction * geometry.cassetteWidth * scale,
        fill = fills[index % fills.size],
        outline = outline,
        outlineWidth = outlineWidth,
      )
    }
  }
}

private fun DrawScope.drawStar(
  center: Offset,
  radius: Float,
  fill: Color,
  outline: Color,
  outlineWidth: Float,
) {
  val path =
    Path().apply {
      val steps = StarPoints * 2
      for (step in 0 until steps) {
        val angle = step * PI.toFloat() / StarPoints - QuarterTurn
        val reach = if (step % 2 == 0) radius else radius * StarInnerRatio
        val point = Offset(center.x + reach * cos(angle), center.y + reach * sin(angle))
        if (step == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
      }
      close()
    }
  drawPath(path, fill)
  drawPath(path, outline, style = Stroke(outlineWidth))
}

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
