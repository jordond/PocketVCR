package com.pocketvcr.designsystem.kit.button

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import com.composeunstyled.UnstyledButton
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.foundation.pressIntoShadow
import com.pocketvcr.designsystem.kit.foundation.rememberPressProgress
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.ShadowCast
import com.pocketvcr.designsystem.theme.Theme

/**
 * [latched] holds the button down on its shadow without a touch, the way a deck's key stays down
 * while its mode runs. [lit] marks the key of the mode that is running: its face takes the primary
 * colour and its ring is heavier, so it reads at a glance among keys that are only at rest.
 */
@Composable
internal fun RoundButton(
  icon: ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  fill: Color = Theme.colors.surface,
  size: Dp = Theme.sizes.transport,
  iconSize: Dp = Theme.sizes.iconMedium,
  enabled: Boolean = true,
  latched: Boolean = false,
  lit: Boolean = false,
  iconModifier: Modifier = Modifier,
  interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
  val focused by interactionSource.collectIsFocusedAsState()
  val press = rememberPressProgress(interactionSource, latched)

  val colors = Theme.colors
  val shape = Theme.shapes.circle
  val lit = lit && enabled
  val face =
    when {
      !enabled -> colors.surface
      lit -> colors.primary
      else -> fill
    }
  val outline =
    when {
      !enabled -> colors.contentMuted
      focused -> colors.focusRing
      else -> colors.outline
    }

  UnstyledButton(
    onClick = onClick,
    enabled = enabled,
    interactionSource = interactionSource,
    indication = null,
    modifier =
      modifier
        .size(size)
        .then(
          if (enabled) {
            Modifier.pressIntoShadow(
              progress = press,
              elevation = Theme.elevation.sm,
              shape = shape,
              shadowColor = colors.shadow,
              cast = ShadowCast.Below,
            )
          } else {
            Modifier
          },
        ).clip(shape)
        .background(face, shape)
        .border(if (lit) Theme.borders.bold else Theme.borders.regular, outline, shape),
  ) {
    Icon(
      icon = icon,
      contentDescription = contentDescription,
      modifier = iconModifier,
      tint = if (enabled) colors.contentFor(face) else colors.contentMuted,
      size = iconSize,
    )
  }
}

private class PreviewRoundButton(
  val enabled: Boolean = true,
  val latched: Boolean = false,
  val lit: Boolean = false,
  val play: Boolean = false,
  val ground: Ground = Ground.Paper,
)

private class RoundButtonProvider : PreviewParameterProvider<PreviewRoundButton> {
  override val values =
    sequenceOf(
      PreviewRoundButton(),
      PreviewRoundButton(latched = true),
      PreviewRoundButton(latched = true, lit = true),
      PreviewRoundButton(enabled = false),
      PreviewRoundButton(play = true),
      PreviewRoundButton(ground = Ground.Night),
      PreviewRoundButton(latched = true, lit = true, ground = Ground.Night),
    )
}

@Preview
@Composable
private fun RoundButtonPreview(
  @PreviewParameter(RoundButtonProvider::class) button: PreviewRoundButton,
) {
  PreviewTheme(button.ground, fillWindow = false) {
    RoundButton(
      icon = Icons.Play,
      contentDescription = "Play",
      onClick = {},
      fill = if (button.play) Theme.colors.highlight else Theme.colors.surface,
      size = if (button.play) Theme.sizes.transportPlay else Theme.sizes.transport,
      iconSize = if (button.play) Theme.sizes.iconPlay else Theme.sizes.iconMedium,
      enabled = button.enabled,
      latched = button.latched,
      lit = button.lit,
    )
  }
}
