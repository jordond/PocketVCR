package com.pocketvcr.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.composeunstyled.CheckedIndicator
import com.composeunstyled.UnstyledCheckbox
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.theme.Theme

@Composable
fun Checkbox(
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  contentDescription: String? = null,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val focused by interactionSource.collectIsFocusedAsState()

  val colors = Theme.colors
  val shape = Theme.shapes.xs
  val fill = if (checked && enabled) colors.primary else colors.surface
  val outline =
    when {
      !enabled -> colors.contentMuted
      focused -> colors.focusRing
      else -> colors.outline
    }

  UnstyledCheckbox(
    checked = checked,
    onCheckedChange = onCheckedChange,
    modifier = modifier.size(Theme.sizes.touchTarget),
    enabled = enabled,
    interactionSource = interactionSource,
    accessibilityLabel = contentDescription,
  ) {
    Box(Modifier.size(Theme.sizes.touchTarget), contentAlignment = Alignment.Center) {
      Box(
        modifier =
          Modifier
            .size(Theme.sizes.checkbox)
            .background(fill, shape)
            .border(Theme.borders.regular, outline, shape),
        contentAlignment = Alignment.Center,
      ) {
        CheckedIndicator {
          Icon(
            icon = Icons.Check,
            tint = if (enabled) colors.onPrimary else colors.contentMuted,
            size = Theme.sizes.iconSmall,
          )
        }
      }
    }
  }
}

private class PreviewCheckbox(
  val checked: Boolean,
  val enabled: Boolean = true,
)

private class CheckboxProvider : PreviewParameterProvider<PreviewCheckbox> {
  override val values =
    sequenceOf(
      PreviewCheckbox(checked = false),
      PreviewCheckbox(checked = true),
      PreviewCheckbox(checked = false, enabled = false),
      PreviewCheckbox(checked = true, enabled = false),
    )
}

@Preview
@Composable
private fun CheckboxPreview(
  @PreviewParameter(CheckboxProvider::class) checkbox: PreviewCheckbox,
) {
  Theme {
    Box(Modifier.background(Theme.colors.ground).padding(Theme.spacing.md)) {
      Checkbox(checked = checkbox.checked, onCheckedChange = {}, enabled = checkbox.enabled)
    }
  }
}
