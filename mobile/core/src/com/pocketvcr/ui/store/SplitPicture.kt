package com.pocketvcr.ui.store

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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.pocketvcr.designsystem.kit.foundation.OutlineOverlay
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Palette
import com.pocketvcr.designsystem.theme.Theme
import kotlin.math.roundToInt

private const val PictureAspect = 4f / 3f

/**
 * Draws the left half of [first] and the right half of [second], the same frame in two looks. While the frames are
 * null the picture keeps its place, dark, and they fade in when they come.
 */
@Composable
internal fun SplitPicture(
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
 * Gives null when either has no size, which would scale the image by nothing or by infinitely much.
 */
internal fun croppedTo(
  area: Size,
  image: IntSize,
): IntSize? {
  if (area.width <= 0f || area.height <= 0f || image.width <= 0 || image.height <= 0) return null
  val scale = maxOf(area.width / image.width, area.height / image.height)
  return IntSize((area.width / scale).roundToInt(), (area.height / scale).roundToInt())
}

@Composable
private fun SplitPictureSample() {
  SplitPicture(
    first = null,
    second = null,
    firstName = "Camcorder",
    secondName = "Broadcast",
    description = "",
    modifier = Modifier.padding(Theme.spacing.md),
  )
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun SplitPicturePreview() {
  PreviewTheme(ground = Ground.Till, fillWindow = false) { SplitPictureSample() }
}

@LargeTextPreview
@Composable
private fun SplitPictureLargeTextPreview() {
  PreviewTheme(ground = Ground.Till, fillWindow = false) { SplitPictureSample() }
}
