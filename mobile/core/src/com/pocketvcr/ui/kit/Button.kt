package com.pocketvcr.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.composeunstyled.UnstyledButton
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.theme.LocalContentColor
import com.pocketvcr.ui.theme.LocalTextStyle
import com.pocketvcr.ui.theme.ShadowCast
import com.pocketvcr.ui.theme.Theme
import org.jetbrains.compose.resources.StringResource

enum class ButtonVariant {
  Primary,
  Highlight,
  Outline,
  Danger,
}

enum class ButtonSize {
  Small,
  Medium,
  Large,
}

@Composable
fun Button(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  variant: ButtonVariant = ButtonVariant.Primary,
  size: ButtonSize = ButtonSize.Medium,
  enabled: Boolean = true,
  loading: Boolean = false,
  fullWidth: Boolean = false,
  leadingIcon: ImageVector? = null,
  trailing: (@Composable () -> Unit)? = null,
  elevation: Dp = Theme.elevation.none,
  content: @Composable () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val focused by interactionSource.collectIsFocusedAsState()
  val pressed by interactionSource.collectIsPressedAsState()
  val hovered by interactionSource.collectIsHoveredAsState()
  val press = rememberPressProgress(interactionSource)

  val colors = Theme.colors
  val shape = Theme.shapes.pill
  // An outline button is flat and clear on paper. On a colour ground it is given an elevation, and
  // with it the surface fill, so it stands off the colour as a raised icon button does.
  val lifted = variant == ButtonVariant.Outline && elevation > 0.dp
  val raised = enabled && (variant != ButtonVariant.Outline || lifted)
  val fill =
    when {
      !enabled -> colors.surface
      variant == ButtonVariant.Primary -> colors.primary
      variant == ButtonVariant.Highlight -> colors.highlight
      variant == ButtonVariant.Danger -> colors.danger
      pressed || lifted || hovered -> colors.surface
      else -> Color.Transparent
    }
  val contentColor = if (enabled) colors.contentFor(fill) else colors.contentMuted
  val outline =
    when {
      !enabled -> colors.contentMuted
      focused -> colors.focusRing
      else -> colors.outline
    }

  UnstyledButton(
    onClick = onClick,
    enabled = enabled && !loading,
    contentPadding = PaddingValues(horizontal = ButtonDefaults.horizontalPadding(size)),
    interactionSource = interactionSource,
    indication = null,
    modifier =
      modifier
        .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
        .heightIn(min = ButtonDefaults.height(size))
        .then(
          if (raised) {
            Modifier.pressIntoShadow(
              progress = press,
              elevation = if (lifted) elevation else Theme.elevation.sm,
              shape = shape,
              shadowColor = colors.shadow,
              cast = ShadowCast.Diagonal,
            )
          } else {
            Modifier
          },
        ).clip(shape)
        .background(fill, shape)
        .border(Theme.borders.regular, outline, shape),
  ) {
    CompositionLocalProvider(
      LocalContentColor provides contentColor,
      LocalTextStyle provides ButtonDefaults.textStyle(size),
    ) {
      Row(
        modifier = Modifier.graphicsLayer { alpha = if (loading) 0f else 1f },
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (leadingIcon != null) {
          Icon(leadingIcon, size = ButtonDefaults.iconSize(size))
        }
        content()
        trailing?.invoke()
      }
      if (loading) {
        Spinner(size = ButtonDefaults.iconSize(size))
      }
    }
  }
}

@Composable
fun Button(
  text: StringResource,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  variant: ButtonVariant = ButtonVariant.Primary,
  size: ButtonSize = ButtonSize.Medium,
  enabled: Boolean = true,
  loading: Boolean = false,
  fullWidth: Boolean = false,
  leadingIcon: ImageVector? = null,
  trailing: (@Composable () -> Unit)? = null,
  elevation: Dp = Theme.elevation.none,
) = Button(
  onClick = onClick,
  modifier = modifier,
  variant = variant,
  size = size,
  enabled = enabled,
  loading = loading,
  fullWidth = fullWidth,
  leadingIcon = leadingIcon,
  trailing = trailing,
  elevation = elevation,
) {
  Text(text, maxLines = 1)
}

private object ButtonDefaults {
  @Composable
  fun height(size: ButtonSize): Dp =
    when (size) {
      ButtonSize.Small -> Theme.sizes.controlSmall
      ButtonSize.Medium -> Theme.sizes.controlMedium
      ButtonSize.Large -> Theme.sizes.controlLarge
    }

  @Composable
  fun horizontalPadding(size: ButtonSize): Dp =
    when (size) {
      ButtonSize.Small -> Theme.spacing.md
      ButtonSize.Medium -> Theme.spacing.lg
      ButtonSize.Large -> Theme.spacing.xl
    }

  @Composable
  fun textStyle(size: ButtonSize): TextStyle =
    when (size) {
      ButtonSize.Small, ButtonSize.Medium -> Theme.typography.buttonSmall
      ButtonSize.Large -> Theme.typography.button
    }

  @Composable
  fun iconSize(size: ButtonSize): Dp =
    when (size) {
      ButtonSize.Small, ButtonSize.Medium -> Theme.sizes.iconSmall
      ButtonSize.Large -> Theme.sizes.iconMedium
    }
}

private class PreviewButton(
  val variant: ButtonVariant,
  val size: ButtonSize = ButtonSize.Medium,
  val enabled: Boolean = true,
  val loading: Boolean = false,
  val leadingIcon: ImageVector? = null,
)

private class ButtonProvider : PreviewParameterProvider<PreviewButton> {
  override val values =
    sequenceOf(
      PreviewButton(ButtonVariant.Primary),
      PreviewButton(ButtonVariant.Highlight, size = ButtonSize.Small),
      PreviewButton(ButtonVariant.Outline, size = ButtonSize.Large, leadingIcon = Icons.Add),
      PreviewButton(ButtonVariant.Danger),
      PreviewButton(ButtonVariant.Primary, enabled = false),
      PreviewButton(ButtonVariant.Primary, loading = true),
    )
}

@Preview
@Composable
private fun ButtonPreview(
  @PreviewParameter(ButtonProvider::class) button: PreviewButton,
) {
  Theme {
    Box(Modifier.background(Theme.colors.ground).padding(Theme.spacing.md)) {
      Button(
        onClick = {},
        variant = button.variant,
        size = button.size,
        enabled = button.enabled,
        loading = button.loading,
        leadingIcon = button.leadingIcon,
      ) {
        Text("Record", maxLines = 1)
      }
    }
  }
}

@Preview
@Composable
private fun ButtonTrailingPreview() {
  Theme {
    Box(Modifier.background(Theme.colors.ground).padding(Theme.spacing.md)) {
      Button(
        onClick = {},
        size = ButtonSize.Large,
        trailing = { Icon(Icons.Chevron, size = ButtonDefaults.iconSize(ButtonSize.Large)) },
      ) {
        Text("Add a video", maxLines = 1)
      }
    }
  }
}

@Preview
@Composable
private fun ButtonFullWidthPreview() {
  Theme {
    Box(Modifier.background(Theme.colors.ground).padding(Theme.spacing.md)) {
      Button(onClick = {}, size = ButtonSize.Large, fullWidth = true) {
        Text("Record", maxLines = 1)
      }
    }
  }
}
