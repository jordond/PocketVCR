package com.pocketvcr.designsystem.kit.button

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import com.composeunstyled.UnstyledButton
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.foundation.pressIntoShadow
import com.pocketvcr.designsystem.kit.foundation.rememberPressProgress
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.ShadowCast
import com.pocketvcr.designsystem.theme.Theme

/**
 * [fill] replaces the surface for a button that has to stand out, and [tint] goes on it. [size] is the drawn circle:
 * the touch target never shrinks below [Sizes.touchTarget][com.pocketvcr.designsystem.theme.Sizes.touchTarget].
 */
@Composable
internal fun IconButton(
  icon: ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  elevation: Dp = Theme.elevation.none,
  fill: Color? = null,
  tint: Color? = null,
  size: Dp = Theme.sizes.controlSmall,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val focused by interactionSource.collectIsFocusedAsState()
  val pressed by interactionSource.collectIsPressedAsState()
  val press = rememberPressProgress(interactionSource)
  val hovered by interactionSource.collectIsHoveredAsState()

  val colors = Theme.colors
  val shape = Theme.shapes.circle
  val raised = enabled && elevation > 0.dp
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
    modifier = modifier.size(max(Theme.sizes.touchTarget, size)),
  ) {
    Box(
      modifier =
        Modifier
          .size(size)
          .then(
            if (raised) {
              Modifier.pressIntoShadow(press, elevation, shape, colors.shadow, ShadowCast.Diagonal)
            } else {
              Modifier
            },
          ).background(fill ?: if (pressed || raised || hovered) colors.surface else Color.Transparent, shape)
          .border(Theme.borders.regular, outline, shape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        icon = icon,
        contentDescription = contentDescription,
        tint = if (enabled) tint ?: colors.content else colors.contentMuted,
      )
    }
  }
}

private class PreviewIconButton(
  val enabled: Boolean = true,
  val raised: Boolean = false,
  val filled: Boolean = false,
  val large: Boolean = false,
  val ground: Ground = Ground.Paper,
)

private class IconButtonProvider : PreviewParameterProvider<PreviewIconButton> {
  override val values =
    sequenceOf(
      PreviewIconButton(),
      PreviewIconButton(enabled = false),
      PreviewIconButton(raised = true, ground = Ground.Aisle),
      PreviewIconButton(raised = true, filled = true, ground = Ground.Till),
      PreviewIconButton(large = true),
      PreviewIconButton(ground = Ground.Night),
    )
}

@Preview
@Composable
private fun IconButtonPreview(
  @PreviewParameter(IconButtonProvider::class) button: PreviewIconButton,
) {
  PreviewTheme(button.ground, fillWindow = false) {
    IconButton(
      icon = Icons.Settings,
      contentDescription = "Settings",
      onClick = {},
      enabled = button.enabled,
      elevation = if (button.raised) Theme.elevation.sm else Theme.elevation.none,
      fill = if (button.filled) Theme.colors.highlight else null,
      size = if (button.large) Theme.sizes.controlMedium else Theme.sizes.controlSmall,
    )
  }
}
