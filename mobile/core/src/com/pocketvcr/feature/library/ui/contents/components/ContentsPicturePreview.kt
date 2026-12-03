package com.pocketvcr.feature.library.ui.contents.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.pocketvcr.designsystem.kit.foundation.Surface
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.contents.PictureCut
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.contents_osd_picture
import com.pocketvcr.resources.contents_picture_preview
import com.pocketvcr.ui.copy.clock
import com.pocketvcr.ui.hardware.television.OsdOverlay
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private const val PreviewRatio = 3f / 2f
private const val Thirds = 3
private const val GridAlpha = 0.7f

/**
 * Shows the picture of video [number] as it will play: turned, and cut to [shape] (width over height) or, with
 * none, to its own shape, as close as [cut] says. A finger slides the picture and two zoom it, and [onSettle]
 * hears when they lift. The slider on the bar does the zoom for a screen reader.
 */
@Composable
internal fun ContentsPicturePreview(
  picture: ImageBitmap?,
  number: Int,
  at: Duration,
  shape: Float?,
  cut: MutableState<PictureCut>,
  onSettle: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val description = stringResource(Res.string.contents_picture_preview, number)
  val own = picture?.let { it.width.toFloat() / it.height }
  val shown = shape ?: own ?: PreviewRatio
  val shapes by rememberUpdatedState((own ?: shown) to shown)
  val settle by rememberUpdatedState(onSettle)
  Surface(
    modifier = modifier.fillMaxWidth().aspectRatio(PreviewRatio).semantics { contentDescription = description },
    color = Theme.colors.outline,
    elevation = Theme.elevation.md,
  ) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      Canvas(
        Modifier
          .aspectRatio(shown, matchHeightConstraintsFirst = shown < PreviewRatio)
          .clipToBounds()
          .pointerInput(Unit) {
            detectTransformGestures { _, pan, zoom, _ ->
              val (video, cutTo) = shapes
              cut.value = cut.value.zoomedBy(zoom).slid(pan.x / size.width, pan.y / size.height, video, cutTo)
            }
          }.pointerInput(Unit) {
            awaitEachGesture {
              awaitFirstDown(requireUnconsumed = false)
              do {
                val event = awaitPointerEvent()
              } while (event.changes.any { it.pressed })
              settle()
            }
          },
      ) {
        if (picture != null) drawCut(picture, cut.value, shown)
        drawThirds()
      }
    }
    OsdOverlay(
      modifier = Modifier.clearAndSetSemantics { },
      topLeft = stringResource(Res.string.contents_osd_picture),
      topRight = at.clock(),
    )
  }
}

internal fun DrawScope.drawCut(
  picture: ImageBitmap,
  cut: PictureCut,
  shape: Float,
) {
  val region = cut.region(picture.width.toFloat() / picture.height, shape)
  val width = (region.width * picture.width).roundToInt().coerceIn(1, picture.width)
  val height = (region.height * picture.height).roundToInt().coerceIn(1, picture.height)
  drawImage(
    image = picture,
    srcOffset =
      IntOffset(
        (region.left * picture.width).roundToInt().coerceIn(0, picture.width - width),
        (region.top * picture.height).roundToInt().coerceIn(0, picture.height - height),
      ),
    srcSize = IntSize(width, height),
    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
  )
}

private fun DrawScope.drawThirds() {
  val line = Color.White.copy(alpha = GridAlpha)
  val stroke = 1.dp.toPx()
  for (third in 1 until Thirds) {
    val x = size.width * third / Thirds
    val y = size.height * third / Thirds
    drawLine(line, Offset(x, 0f), Offset(x, size.height), stroke)
    drawLine(line, Offset(0f, y), Offset(size.width, y), stroke)
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun ContentsPicturePreviewPreview() {
  PreviewTheme(ground = Ground.Aisle, fillWindow = false) {
    ContentsPicturePreview(
      picture = null,
      number = 2,
      at = 10.seconds,
      shape = 4f / 3f,
      cut = remember { mutableStateOf(PictureCut()) },
      onSettle = {},
      modifier = Modifier.padding(Theme.spacing.lg),
    )
  }
}
