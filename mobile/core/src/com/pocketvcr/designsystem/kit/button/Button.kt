package com.pocketvcr.designsystem.kit.button

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.feedback.Spinner
import com.pocketvcr.designsystem.kit.foundation.pressIntoShadow
import com.pocketvcr.designsystem.kit.foundation.rememberPressProgress
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.LocalContentColor
import com.pocketvcr.designsystem.theme.LocalTextStyle
import com.pocketvcr.designsystem.theme.ShadowCast
import com.pocketvcr.designsystem.theme.Theme
import org.jetbrains.compose.resources.StringResource

internal enum class ButtonVariant {
  Primary,
  Highlight,
  Outline,
  Danger,

  /**
   * Flat on the surface, with its outline and its words in the danger colour.
   */
  DangerOutline,
}

internal enum class ButtonSize {
  Small,
  Medium,
  Large,
}

@Composable
internal fun Button(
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
  val warns = variant == ButtonVariant.DangerOutline
  val raised = enabled && !warns && (variant != ButtonVariant.Outline || lifted)
  val fill =
    when {
      !enabled -> colors.surface
      variant == ButtonVariant.Primary -> colors.primary
      variant == ButtonVariant.Highlight -> colors.highlight
      variant == ButtonVariant.Danger -> colors.danger
      warns -> colors.surface
      pressed || lifted || hovered -> colors.surface
      else -> Color.Transparent
    }
  val contentColor =
    when {
      !enabled -> colors.contentMuted
      warns -> colors.danger
      else -> colors.contentFor(fill)
    }
  val outline =
    when {
      !enabled -> colors.contentMuted
      focused -> colors.focusRing
      warns -> colors.danger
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
internal fun Button(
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
  val variant: ButtonVariant = ButtonVariant.Primary,
  val size: ButtonSize = ButtonSize.Medium,
  val enabled: Boolean = true,
  val loading: Boolean = false,
  val fullWidth: Boolean = false,
  val leadingIcon: ImageVector? = null,
  val trailingChevron: Boolean = false,
  val text: String = "Record",
  val ground: Ground = Ground.Paper,
)

private class ButtonProvider : PreviewParameterProvider<PreviewButton> {
  override val values =
    sequenceOf(
      PreviewButton(),
      PreviewButton(ButtonVariant.Highlight, size = ButtonSize.Small),
      PreviewButton(ButtonVariant.Outline, size = ButtonSize.Large, leadingIcon = Icons.Add),
      PreviewButton(ButtonVariant.Danger),
      PreviewButton(enabled = false),
      PreviewButton(loading = true),
      PreviewButton(size = ButtonSize.Large, trailingChevron = true, text = "Add a video"),
      PreviewButton(size = ButtonSize.Large, fullWidth = true),
      PreviewButton(text = "Restore purchases from another device"),
      PreviewButton(ground = Ground.Night),
      PreviewButton(ButtonVariant.Outline, ground = Ground.Till),
    )
}

@Preview
@Composable
private fun ButtonPreview(
  @PreviewParameter(ButtonProvider::class) button: PreviewButton,
) {
  PreviewTheme(button.ground, fillWindow = false) {
    Button(
      onClick = {},
      variant = button.variant,
      size = button.size,
      enabled = button.enabled,
      loading = button.loading,
      fullWidth = button.fullWidth,
      leadingIcon = button.leadingIcon,
      trailing =
        if (button.trailingChevron) {
          { Icon(Icons.Chevron, size = ButtonDefaults.iconSize(button.size)) }
        } else {
          null
        },
    ) {
      Text(button.text, maxLines = 1)
    }
  }
}

@LargeTextPreview
@Composable
private fun ButtonLargeTextPreview(
  @PreviewParameter(ButtonProvider::class) button: PreviewButton,
) = ButtonPreview(button)
