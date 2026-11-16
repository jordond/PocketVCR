package com.pocketvcr.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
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
import com.composeunstyled.UnstyledButton
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.theme.Theme

@Composable
fun IconButton(
  icon: ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val focused by interactionSource.collectIsFocusedAsState()
  val pressed by interactionSource.collectIsPressedAsState()
  val hovered by interactionSource.collectIsHoveredAsState()

  val colors = Theme.colors
  val shape = Theme.shapes.circle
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
    modifier = modifier.size(Theme.sizes.touchTarget),
  ) {
    Box(
      modifier =
        Modifier
          .size(Theme.sizes.controlSmall)
          .background(if (pressed || hovered) colors.surface else Color.Transparent, shape)
          .border(Theme.borders.regular, outline, shape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        icon = icon,
        contentDescription = contentDescription,
        tint = if (enabled) colors.content else colors.contentMuted,
      )
    }
  }
}

private class IconButtonEnabledProvider : PreviewParameterProvider<Boolean> {
  override val values = sequenceOf(true, false)
}

@Preview
@Composable
private fun IconButtonPreview(
  @PreviewParameter(IconButtonEnabledProvider::class) enabled: Boolean,
) {
  Theme {
    Box(Modifier.background(Theme.colors.ground).padding(Theme.spacing.md)) {
      IconButton(icon = Icons.Settings, contentDescription = "Settings", onClick = {}, enabled = enabled)
    }
  }
}
