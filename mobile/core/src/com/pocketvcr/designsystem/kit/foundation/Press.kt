package com.pocketvcr.designsystem.kit.foundation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.ShadowCast
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.offsetShadow

@Composable
internal fun rememberPressProgress(
  interactionSource: InteractionSource,
  latched: Boolean = false,
): State<Float> {
  val touched by interactionSource.collectIsPressedAsState()
  val pressed = touched || latched
  return animateFloatAsState(
    targetValue = if (pressed) 1f else 0f,
    animationSpec =
      if (pressed) tween(Motion.Fast, easing = Motion.EaseOut) else Motion.Pop,
    label = "PressProgress",
  )
}

/**
 * The face moves onto the shadow and covers it, so the face must be opaque for the press to read.
 */
internal fun Modifier.pressIntoShadow(
  progress: State<Float>,
  elevation: Dp,
  shape: Shape,
  shadowColor: Color,
  cast: ShadowCast,
): Modifier =
  offsetShadow(elevation, shape, shadowColor, cast).graphicsLayer {
    val travel = elevation.toPx() * progress.value
    translationX = if (cast == ShadowCast.Diagonal) travel else 0f
    translationY = travel
  }

internal fun Modifier.pressableShadow(
  press: State<Float>?,
  elevation: Dp,
  shape: Shape,
  shadowColor: Color,
): Modifier =
  if (press != null) {
    pressIntoShadow(press, elevation, shape, shadowColor, ShadowCast.Diagonal)
  } else {
    offsetShadow(elevation, shape, shadowColor)
  }

/**
 * Pass the [interactionSource] the press progress reads: the press shows by [pressIntoShadow] alone.
 */
internal fun Modifier.pressablePrint(
  interactionSource: MutableInteractionSource,
  onClick: () -> Unit,
  onLongClick: (() -> Unit)? = null,
  onLongClickLabel: String? = null,
): Modifier =
  combinedClickable(
    interactionSource = interactionSource,
    indication = null,
    role = Role.Button,
    onLongClickLabel = onLongClickLabel,
    onLongClick = onLongClick,
    onClick = onClick,
  )

private class PreviewPress(
  val progress: Float,
  val cast: ShadowCast = ShadowCast.Diagonal,
  val ground: Ground = Ground.Paper,
)

private class PressProvider : PreviewParameterProvider<PreviewPress> {
  override val values =
    sequenceOf(
      PreviewPress(0f),
      PreviewPress(0.5f),
      PreviewPress(1f),
      PreviewPress(0f, cast = ShadowCast.Below),
      PreviewPress(1f, cast = ShadowCast.Below),
      PreviewPress(0f, ground = Ground.Night),
    )
}

@Preview
@Composable
private fun PressIntoShadowPreview(
  @PreviewParameter(PressProvider::class) press: PreviewPress,
) {
  PreviewTheme(press.ground, fillWindow = false) {
    val colors = Theme.colors
    val shape = Theme.shapes.md
    val progress = remember(press) { mutableFloatStateOf(press.progress) }
    Box(
      Modifier
        .size(Theme.sizes.sticker)
        .pressIntoShadow(progress, Theme.elevation.md, shape, colors.shadow, press.cast)
        .background(colors.surface, shape)
        .border(Theme.borders.regular, colors.outline, shape),
    )
  }
}
