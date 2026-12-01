package com.pocketvcr.designsystem.kit.overlay

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.composeunstyled.DropdownMenuPanel
import com.composeunstyled.UnstyledDropdownMenu
import com.composeunstyled.UnstyledDropdownMenuItem
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.kit.button.IconButton
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.LocalContentColor
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.offsetShadow

@Composable
internal fun DropdownMenu(
  expanded: Boolean,
  onExpandedChange: (Boolean) -> Unit,
  anchor: @Composable () -> Unit,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val colors = Theme.colors
  val shape = Theme.shapes.sm
  val elevation = Theme.elevation.sm
  // Read while the panel is measured, so an anchor that changes size does not recompose the menu.
  val anchorWidth = remember { mutableIntStateOf(0) }

  UnstyledDropdownMenu(
    expanded = expanded,
    onExpandedChange = onExpandedChange,
    modifier = modifier,
    sideOffset = Theme.spacing.xs,
    panel = {
      DropdownMenuPanel(
        // The panel is its own window, clipped to its bounds: the shadow is drawn in this padding.
        modifier = Modifier.padding(end = elevation, bottom = elevation),
        enter = fadeIn(tween(Motion.Fast)),
        exit = fadeOut(tween(Motion.Fast)),
      ) {
        CompositionLocalProvider(LocalContentColor provides colors.content) {
          Column(
            modifier =
              Modifier
                .width(IntrinsicSize.Max)
                .layout { measurable, constraints ->
                  val atLeast = anchorWidth.intValue.coerceIn(constraints.minWidth, constraints.maxWidth)
                  val placeable = measurable.measure(constraints.copy(minWidth = atLeast))
                  layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                }.offsetShadow(elevation, shape, colors.shadow)
                .clip(shape)
                .background(colors.surface, shape)
                .border(Theme.borders.regular, colors.outline, shape)
                .padding(Theme.borders.regular)
                .padding(vertical = Theme.spacing.xs),
          ) {
            content()
          }
        }
      }
    },
    anchor = {
      Box(Modifier.onSizeChanged { anchorWidth.intValue = it.width }) { anchor() }
    },
  )
}

/**
 * A null [selected] marks an item outside a set of choices, with no slot for the check.
 */
@Composable
internal fun DropdownMenuItem(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  leadingIcon: ImageVector? = null,
  enabled: Boolean = true,
  selected: Boolean? = null,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val focused by interactionSource.collectIsFocusedAsState()

  val colors = Theme.colors
  val active = enabled && (pressed || focused)
  val contentColor =
    when {
      !enabled -> colors.contentMuted
      active -> colors.onHighlight
      else -> colors.content
    }

  UnstyledDropdownMenuItem(
    onClick = onClick,
    modifier =
      modifier
        .fillMaxWidth()
        .background(if (active) colors.highlight else Color.Transparent),
    enabled = enabled,
    interactionSource = interactionSource,
  ) {
    Row(
      // The row holds the height, so the text is centred in it.
      modifier =
        Modifier.fillMaxWidth().heightIn(min = Theme.sizes.controlSmall).padding(horizontal = Theme.spacing.md),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (leadingIcon != null) {
        Icon(leadingIcon, tint = contentColor, size = Theme.sizes.iconSmall)
      }
      Text(
        text,
        color = contentColor,
        style = Theme.typography.buttonSmall,
        maxLines = 1,
        modifier = Modifier.weight(1f),
      )
      if (selected != null) {
        Box(Modifier.size(Theme.sizes.iconSmall)) {
          if (selected) Icon(Icons.Check, tint = contentColor, size = Theme.sizes.iconSmall)
        }
      }
    }
  }
}

private class PreviewDropdownMenu(
  val choices: Boolean = false,
  val ground: Ground = Ground.Paper,
)

private class DropdownMenuProvider : PreviewParameterProvider<PreviewDropdownMenu> {
  override val values =
    sequenceOf(
      PreviewDropdownMenu(),
      PreviewDropdownMenu(choices = true),
      PreviewDropdownMenu(ground = Ground.Night),
      PreviewDropdownMenu(choices = true, ground = Ground.Aisle),
    )
}

@Preview
@Composable
private fun DropdownMenuPreview(
  @PreviewParameter(DropdownMenuProvider::class) menu: PreviewDropdownMenu,
) {
  PreviewTheme(menu.ground, fillWindow = false) {
    if (menu.choices) {
      DropdownMenu(
        expanded = true,
        onExpandedChange = {},
        anchor = { Button(onClick = {}, variant = ButtonVariant.Outline) { Text("Newest first") } },
      ) {
        DropdownMenuItem(text = "Newest first", onClick = {}, selected = true)
        DropdownMenuItem(text = "Oldest first", onClick = {}, selected = false)
        DropdownMenuItem(text = "By the date each video was recorded", onClick = {}, selected = false)
      }
    } else {
      DropdownMenu(
        expanded = true,
        onExpandedChange = {},
        anchor = { IconButton(icon = Icons.More, contentDescription = "More", onClick = {}) },
      ) {
        DropdownMenuItem(text = "Rename", onClick = {}, leadingIcon = Icons.Rename)
        DropdownMenuItem(text = "Share", onClick = {}, leadingIcon = Icons.Share)
        DropdownMenuItem(text = "Save a copy", onClick = {}, leadingIcon = Icons.Save, enabled = false)
      }
    }
  }
}

@LargeTextPreview
@Composable
private fun DropdownMenuLargeTextPreview(
  @PreviewParameter(DropdownMenuProvider::class) menu: PreviewDropdownMenu,
) = DropdownMenuPreview(menu)
