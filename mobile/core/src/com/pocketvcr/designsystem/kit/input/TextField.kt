package com.pocketvcr.designsystem.kit.input

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.composeunstyled.TextInput
import com.composeunstyled.UnstyledTextField
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme

private const val SelectionAlpha = 0.4f

internal enum class TextFieldVariant {
  Plain,
  Hand,
}

@Composable
internal fun TextField(
  state: TextFieldState,
  modifier: Modifier = Modifier,
  label: String? = null,
  placeholder: String? = null,
  error: String? = null,
  variant: TextFieldVariant = TextFieldVariant.Plain,
  enabled: Boolean = true,
  singleLine: Boolean = true,
  keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
  onKeyboardAction: KeyboardActionHandler? = null,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val focused by interactionSource.collectIsFocusedAsState()

  val colors = Theme.colors
  val shape = Theme.shapes.sm
  val textStyle =
    when (variant) {
      TextFieldVariant.Plain -> Theme.typography.body
      TextFieldVariant.Hand -> Theme.typography.hand
    }
  val outline =
    when {
      !enabled -> colors.contentMuted
      error != null -> colors.danger
      focused -> colors.focusRing
      else -> colors.outline
    }

  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
    if (label != null) {
      Text(label, style = Theme.typography.label)
    }
    UnstyledTextField(
      state = state,
      modifier = Modifier.fillMaxWidth(),
      enabled = enabled,
      accessibilityLabel = label,
      cursorBrush = SolidColor(colors.primary),
      selectionColors =
        TextSelectionColors(
          handleColor = colors.primary,
          backgroundColor = colors.primary.copy(alpha = SelectionAlpha),
        ),
      textStyle = textStyle,
      textColor = if (enabled) colors.content else colors.contentMuted,
      lineLimits =
        if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.Default,
      keyboardOptions = keyboardOptions,
      onKeyboardAction = onKeyboardAction,
      interactionSource = interactionSource,
    ) {
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = Theme.sizes.controlMedium)
            .clip(shape)
            .background(colors.surface, shape)
            .border(Theme.borders.regular, outline, shape)
            .padding(horizontal = Theme.spacing.md, vertical = Theme.spacing.sm),
        contentAlignment = Alignment.CenterStart,
      ) {
        TextInput(
          modifier = Modifier.fillMaxWidth(),
          placeholder =
            placeholder?.let {
              { Text(it, color = colors.contentMuted, style = textStyle, maxLines = 1) }
            },
        )
      }
    }
    if (error != null) {
      Text(error, color = colors.danger, style = Theme.typography.caption)
    }
  }
}

private class PreviewTextField(
  val text: String = "",
  val placeholder: String? = null,
  val error: String? = null,
  val variant: TextFieldVariant = TextFieldVariant.Plain,
  val enabled: Boolean = true,
  val ground: Ground = Ground.Paper,
)

private class TextFieldProvider : PreviewParameterProvider<PreviewTextField> {
  override val values =
    sequenceOf(
      PreviewTextField(placeholder = "Summer 1994"),
      PreviewTextField(text = "Birthday party"),
      PreviewTextField(text = "Birthday party", variant = TextFieldVariant.Hand),
      PreviewTextField(error = "A tape needs a name"),
      PreviewTextField(text = "Birthday party", enabled = false),
      PreviewTextField(text = "Grandma's eightieth birthday party at the lake house, summer 1994"),
      PreviewTextField(text = "Birthday party", ground = Ground.Night),
      PreviewTextField(text = "Birthday party", ground = Ground.Counter),
    )
}

@Preview
@Composable
private fun TextFieldPreview(
  @PreviewParameter(TextFieldProvider::class) field: PreviewTextField,
) {
  PreviewTheme(field.ground, fillWindow = false) {
    TextField(
      state = rememberTextFieldState(field.text),
      label = "Name",
      placeholder = field.placeholder,
      error = field.error,
      variant = field.variant,
      enabled = field.enabled,
    )
  }
}

@LargeTextPreview
@Composable
private fun TextFieldLargeTextPreview(
  @PreviewParameter(TextFieldProvider::class) field: PreviewTextField,
) = TextFieldPreview(field)
