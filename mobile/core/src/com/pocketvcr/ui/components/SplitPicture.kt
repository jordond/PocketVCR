package com.pocketvcr.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.pocketvcr.ui.kit.OutlineOverlay
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.Palette
import com.pocketvcr.ui.theme.Theme
import kotlin.math.roundToInt

private const val PictureAspect = 4f / 3f

/**
 * One picture in two looks: the left half of [first] and the right half of [second], which are
 * the same frame, with a line down the middle and a tag naming each half. It is how a format pack
 * is shown before it is bought. While the frames are null the picture keeps its place,
 * dark, and they fade in when they come.
 */
@Composable
fun SplitPicture(
  first: ImageBitmap?,
  second: ImageBitmap?,
  firstName: String,
  secondName: String,
  description: String,
  modifier: Modifier = Modifier,
) {
  val divider = Theme.borders.regular
  val shown by animateFloatAsState(if (first != null && second != null) 1f else 0f, tween(Motion.Base))
  Box(
    modifier
      .fillMaxWidth()
      .aspectRatio(PictureAspect)
      .background(Palette.black)
      .semantics { contentDescription = description },
  ) {
    Canvas(Modifier.fillMaxSize()) {
      val half = size.width / 2f
      if (first != null && second != null) {
        clipRect(right = half) { cropped(first, shown) }
        clipRect(left = half) { cropped(second, shown) }
      }
      drawLine(Palette.white, Offset(half, 0f), Offset(half, size.height), strokeWidth = divider.toPx())
    }
    OutlineOverlay(shape = RectangleShape)
    StandingTag(firstName, Modifier.align(Alignment.BottomStart).padding(Theme.spacing.xs).clearAndSetSemantics {})
    StandingTag(secondName, Modifier.align(Alignment.BottomEnd).padding(Theme.spacing.xs).clearAndSetSemantics {})
  }
}

/** Draws [image] over the whole draw area, cropped about its centre to the area's shape. */
private fun DrawScope.cropped(
  image: ImageBitmap,
  alpha: Float,
) {
  val shown = croppedTo(size, IntSize(image.width, image.height)) ?: return
  drawImage(
    image = image,
    srcOffset = IntOffset((image.width - shown.width) / 2, (image.height - shown.height) / 2),
    srcSize = shown,
    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
    alpha = alpha,
  )
}

/**
 * The part of an [image] that fills an [area] of another shape, cropped about its centre. Null when
 * either has no size, which would scale the image by nothing or by infinitely much.
 */
internal fun croppedTo(
  area: Size,
  image: IntSize,
): IntSize? {
  if (area.width <= 0f || area.height <= 0f || image.width <= 0 || image.height <= 0) return null
  val scale = maxOf(area.width / image.width, area.height / image.height)
  return IntSize((area.width / scale).roundToInt(), (area.height / scale).roundToInt())
}
