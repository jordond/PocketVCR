package app.bekindrewind.ui.kit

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
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import app.bekindrewind.ui.theme.Theme
import com.composeunstyled.TextInput
import com.composeunstyled.UnstyledTextField

private const val SelectionAlpha = 0.4f

enum class TextFieldVariant {
    Plain,
    Hand,
}

@Composable
fun TextField(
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
