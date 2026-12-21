package com.pocketvcr.feature.export.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.RoundButton
import com.pocketvcr.designsystem.kit.foundation.OutlineOverlay
import com.pocketvcr.designsystem.kit.text.Sticker
import com.pocketvcr.designsystem.kit.text.StickerSize
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.motion.LocalMotionFrozen
import com.pocketvcr.designsystem.motion.rememberLast
import com.pocketvcr.designsystem.motion.skipMotion
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.offsetShadow
import com.pocketvcr.feature.export.ui.DrawnPictureEffect
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.export_fresh_copy
import com.pocketvcr.resources.export_preview
import com.pocketvcr.resources.export_preview_play
import com.pocketvcr.resources.export_preview_stop
import com.pocketvcr.ui.copy.tapeLength
import com.pocketvcr.ui.hardware.HardwareColors
import com.pocketvcr.ui.hardware.television.BlueScreen
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

private const val TagTiltDegrees = -4f
private const val StickerTiltDegrees = 8f

/**
 * Shows the copy's picture in a frame of its shape, [aspect], as large as fits the room it is given. A new shape
 * is grown into, with the last picture cut to it until the new one is rendered. The blue screen stands in until the
 * first is. The tag keeps the preview from being taken for the player.
 *
 * With [onToggle], a button in the middle of the picture plays the copy, and [video] is shown in the picture's place
 * while it is [playing]. A tap on the playing picture stops it: a button would cover it, and the text in its corners.
 * The picture stays over the video until the video is [shown].
 */
@Composable
internal fun ExportPreviewPane(
  picture: ImageBitmap?,
  aspect: Float,
  modifier: Modifier = Modifier,
  playing: Boolean = false,
  shown: Boolean = false,
  onToggle: (() -> Unit)? = null,
  video: @Composable (Modifier) -> Unit = {},
) {
  PictureFrame(picture, aspect, modifier, video.takeIf { playing }, covered = !shown) {
    Tag(
      text = Res.string.export_preview,
      modifier = Modifier.align(Alignment.TopStart).offset(x = -Theme.spacing.xxs, y = -Theme.spacing.xs),
      tiltDegrees = TagTiltDegrees,
    )
    if (onToggle != null && (playing || picture != null)) {
      if (playing) {
        val stop = stringResource(Res.string.export_preview_stop)
        Box(
          Modifier
            .matchParentSize()
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics { contentDescription = stop },
        )
      } else {
        RoundButton(
          icon = Icons.Play,
          contentDescription = stringResource(Res.string.export_preview_play),
          onClick = onToggle,
          // The frame leaves room for its shadow, so the middle of the picture is that much back from the box's.
          modifier =
            Modifier
              .align(Alignment.Center)
              .offset(x = -Theme.elevation.lg / 2, y = -Theme.elevation.lg / 2),
          fill = Theme.colors.highlight,
        )
      }
    }
  }
}

/**
 * Shows the finished copy's picture in its shape, with how long it runs and a sticker that it is new.
 */
@Composable
internal fun CopyFrame(
  picture: ImageBitmap?,
  aspect: Float,
  length: Duration,
  modifier: Modifier = Modifier,
) {
  PictureFrame(picture, aspect, modifier, video = null, covered = false) {
    Tag(
      text = length.tapeLength(),
      modifier = Modifier.align(Alignment.BottomEnd).padding(Theme.spacing.sm),
      color = Theme.colors.content,
    )
    Sticker(
      text = stringResource(Res.string.export_fresh_copy),
      modifier = Modifier.align(Alignment.TopEnd).offset(x = Theme.spacing.sm, y = -Theme.spacing.xl),
      tiltDegrees = StickerTiltDegrees,
      size = StickerSize.Small,
    )
  }
}

// [marks] are laid over the frame and may hang past it. [video] takes the picture's place while it is given, under
// the picture while it is [covered].
@Composable
private fun PictureFrame(
  picture: ImageBitmap?,
  aspect: Float,
  modifier: Modifier,
  video: (@Composable (Modifier) -> Unit)?,
  covered: Boolean,
  marks: @Composable BoxScope.() -> Unit,
) {
  val shape = Theme.shapes.sm
  val shown = rememberLast(picture)
  DrawnPictureEffect(shown)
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
      if (video != null) video(Modifier.fillMaxSize())
      if (video == null || covered) {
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
      }
      OutlineOverlay(shape)
    }
    marks()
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
  height: Dp = Theme.sizes.exportStage,
  playing: Boolean = false,
  shown: Boolean = false,
  onToggle: (() -> Unit)? = null,
  video: @Composable (Modifier) -> Unit = {},
) {
  Box(modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) {
    ExportPreviewPane(picture, aspect, playing = playing, shown = shown, onToggle = onToggle, video = video)
  }
}

/**
 * Holds the finished copy in the room the preview had, so a copy of any shape leaves the buttons where they are.
 */
@Composable
internal fun CopyFrameStage(
  picture: ImageBitmap?,
  aspect: Float,
  length: Duration,
  modifier: Modifier = Modifier,
  height: Dp = Theme.sizes.exportStage,
) {
  // The sticker hangs over the frame's top, so a frame as tall as the room leaves it room.
  Box(
    modifier.fillMaxWidth().height(height).padding(top = Theme.spacing.xl),
    contentAlignment = Alignment.Center,
  ) {
    CopyFrame(picture, aspect, length)
  }
}

// Takes the largest size of [aspect], read while measuring, that fits the room. A room with no end one way takes the other, and with none either way the frame is left its own size.
private fun Modifier.fitted(aspect: () -> Float): Modifier =
  layout { measurable, constraints ->
    if (!constraints.hasBoundedWidth && !constraints.hasBoundedHeight) {
      val placeable = measurable.measure(constraints)
      return@layout layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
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

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun CopyFrameStagePreview(
  @PreviewParameter(PreviewShapeProvider::class) shape: PictureShape,
) {
  PreviewTheme(fillWindow = false, ground = Ground.Night) {
    // Frozen, so the sticker is drawn where it comes to rest and not at the start of its arrival.
    CompositionLocalProvider(LocalMotionFrozen provides true) {
      CopyFrameStage(
        picture = null,
        aspect = shape.crop?.aspect ?: (16f / 9f),
        length = 2.minutes,
        modifier = Modifier.padding(Theme.spacing.xl),
      )
    }
  }
}
