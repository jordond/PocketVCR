package com.pocketvcr.feature.export.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Constraints
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.designsystem.kit.foundation.OutlineOverlay
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.motion.rememberLast
import com.pocketvcr.designsystem.motion.skipMotion
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.offsetShadow
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.export_preview
import com.pocketvcr.ui.hardware.HardwareColors
import com.pocketvcr.ui.hardware.television.BlueScreen
import kotlin.math.roundToInt

private const val TagTiltDegrees = -4f

/**
 * Shows the copy's picture in a frame of its shape, [aspect], as large as fits the room it is given. A new shape
 * is grown into, with the last picture cut to it until the new one is rendered. The blue screen stands in until the
 * first is. The tag keeps the preview from being taken for the player.
 */
@Composable
internal fun ExportPreviewPane(
  picture: ImageBitmap?,
  aspect: Float,
  modifier: Modifier = Modifier,
) {
  val shape = Theme.shapes.sm
  val shown = rememberLast(picture)
  val ratio =
    animateFloatAsState(
      targetValue = aspect,
      animationSpec = if (skipMotion()) snap() else tween(Motion.Slow, easing = Motion.EaseOut),
      label = "ExportPreviewShape",
    )
  Box(
    modifier
      // The shadow hangs past the frame, so the frame leaves it room.
      .padding(end = Theme.elevation.lg, bottom = Theme.elevation.lg)
      .fitted { ratio.value },
  ) {
    Box(
      Modifier
        .matchParentSize()
        .offsetShadow(Theme.elevation.lg, shape, Theme.colors.primary)
        .clip(shape)
        .background(HardwareColors.slot),
    ) {
      if (shown == null) {
        BlueScreen(Modifier.fillMaxSize())
      } else {
        Image(
          bitmap = shown,
          contentDescription = null,
          modifier = Modifier.fillMaxSize(),
          contentScale = ContentScale.Crop,
        )
      }
      OutlineOverlay(shape)
    }
    Tag(
      text = Res.string.export_preview,
      modifier = Modifier.align(Alignment.TopStart).offset(x = -Theme.spacing.xxs, y = -Theme.spacing.xs),
      tiltDegrees = TagTiltDegrees,
    )
  }
}

/**
 * Holds the preview in a room of one height, so the controls under it stay put when the shape changes.
 */
@Composable
internal fun ExportPreviewStage(
  picture: ImageBitmap?,
  aspect: Float,
  modifier: Modifier = Modifier,
) {
  Box(modifier.fillMaxWidth().height(Theme.sizes.exportStage), contentAlignment = Alignment.Center) {
    ExportPreviewPane(picture, aspect)
  }
}

// Takes the largest size of [aspect], read while measuring, that fits the room. A room with no end takes its width.
private fun Modifier.fitted(aspect: () -> Float): Modifier =
  layout { measurable, constraints ->
    val ratio = aspect()
    val widest = if (constraints.hasBoundedWidth) constraints.maxWidth else (constraints.maxHeight * ratio).roundToInt()
    var width = widest
    var height = (width / ratio).roundToInt()
    if (constraints.hasBoundedHeight && height > constraints.maxHeight) {
      height = constraints.maxHeight
      width = (height * ratio).roundToInt()
    }
    val placeable = measurable.measure(Constraints.fixed(width, height))
    layout(width, height) { placeable.place(0, 0) }
  }

private class PreviewShapeProvider : PreviewParameterProvider<PictureShape> {
  override val values = PictureShape.entries.asSequence()
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun ExportPreviewStagePreview(
  @PreviewParameter(PreviewShapeProvider::class) shape: PictureShape,
) {
  PreviewTheme(fillWindow = false, ground = Ground.Night) {
    ExportPreviewStage(
      picture = null,
      aspect = shape.crop?.aspect ?: (16f / 9f),
      modifier = Modifier.padding(Theme.spacing.md),
    )
  }
}
