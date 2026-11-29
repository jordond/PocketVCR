package com.pocketvcr.designsystem.kit.text

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.util.lerp
import com.pocketvcr.designsystem.kit.foundation.rememberPrintDensity
import com.pocketvcr.designsystem.motion.LocalMotionFrozen
import com.pocketvcr.designsystem.motion.skipMotion
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.offsetShadow

private const val ArrivalScale = 0.6f
private const val RestingTiltDegrees = -8f
private const val MaxLines = 3
private const val MaxTextScale = 1.3f

internal enum class StickerSize {
  Regular,
  Small,
}

@Composable
internal fun Sticker(
  text: String,
  modifier: Modifier = Modifier,
  color: Color = Theme.colors.highlight,
  contentColor: Color = Theme.colors.contentFor(color),
  tiltDegrees: Float = RestingTiltDegrees,
  size: StickerSize = StickerSize.Regular,
  elevation: Dp = Theme.elevation.none,
) {
  val still = skipMotion()
  val arrival = remember { Animatable(if (still) 1f else 0f) }
  LaunchedEffect(arrival) { arrival.animateTo(1f, Motion.Pop) }

  val shape = Theme.shapes.circle
  val small = size == StickerSize.Small
  Box(
    modifier =
      modifier
        .size(if (small) Theme.sizes.stickerSmall else Theme.sizes.sticker)
        .graphicsLayer {
          val scale = lerp(ArrivalScale, 1f, arrival.value)
          scaleX = scale
          scaleY = scale
          rotationZ = tiltDegrees * arrival.value
        }.offsetShadow(elevation, shape, Theme.colors.shadow)
        .background(color, shape)
        .border(
          width = if (small) Theme.borders.thin else Theme.borders.regular,
          color = Theme.colors.outline,
          shape = shape,
        ).padding(if (small) Theme.spacing.xxs else Theme.spacing.xs),
    contentAlignment = Alignment.Center,
  ) {
    // A sticker is a fixed size, so its words grow with the system's text size only so far.
    CompositionLocalProvider(LocalDensity provides rememberPrintDensity(MaxTextScale)) {
      FittedText(
        text = text,
        color = contentColor,
        style = if (small) Theme.typography.stickerSmall else Theme.typography.tag,
        maxLines = MaxLines,
        round = true,
      )
    }
  }
}

private class PreviewSticker(
  val text: String,
  val size: StickerSize = StickerSize.Regular,
  val raised: Boolean = false,
  val ground: Ground = Ground.Paper,
)

private class StickerProvider : PreviewParameterProvider<PreviewSticker> {
  override val values =
    sequenceOf(
      PreviewSticker("New"),
      PreviewSticker("Be kind rewind"),
      PreviewSticker("New", size = StickerSize.Small),
      PreviewSticker("Do not tape over", size = StickerSize.Small),
      PreviewSticker("New", raised = true, ground = Ground.Aisle),
      PreviewSticker("New", ground = Ground.Night),
    )
}

@Preview
@Composable
private fun StickerPreview(
  @PreviewParameter(StickerProvider::class) sticker: PreviewSticker,
) {
  PreviewTheme(sticker.ground, fillWindow = false) {
    // Frozen, so the sticker is drawn where it comes to rest and not at the start of its arrival.
    CompositionLocalProvider(LocalMotionFrozen provides true) {
      Sticker(
        text = sticker.text,
        size = sticker.size,
        elevation = if (sticker.raised) Theme.elevation.sm else Theme.elevation.none,
      )
    }
  }
}

@LargeTextPreview
@Composable
private fun StickerLargeTextPreview(
  @PreviewParameter(StickerProvider::class) sticker: PreviewSticker,
) = StickerPreview(sticker)
