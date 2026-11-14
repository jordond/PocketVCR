package com.pocketvcr.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.composeunstyled.SelectedIndicator
import com.composeunstyled.UnstyledRadioButton
import com.composeunstyled.UnstyledRadioGroup
import com.pocketvcr.ui.theme.Theme

@Composable
fun <T> SwatchPicker(
  value: T?,
  onValueChange: (T) -> Unit,
  options: List<T>,
  swatchColor: (T) -> Color,
  swatchDescription: @Composable (T) -> String,
  modifier: Modifier = Modifier,
  contentDescription: String? = null,
) {
  val colors = Theme.colors
  val shape = Theme.shapes.circle

  UnstyledRadioGroup(
    value = value,
    onValueChange = onValueChange,
    modifier = modifier,
    accessibilityLabel = contentDescription,
  ) {
    Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
      options.forEach { option ->
        key(option) {
          val description = swatchDescription(option)
          UnstyledRadioButton(
            value = option,
            modifier =
              Modifier
                .size(Theme.sizes.touchTarget)
                .semantics { this.contentDescription = description },
          ) {
            Box(
              modifier = Modifier.size(Theme.sizes.touchTarget),
              contentAlignment = Alignment.Center,
            ) {
              SelectedIndicator {
                Box(
                  Modifier
                    .size(Theme.sizes.touchTarget)
                    .border(Theme.borders.regular, colors.focusRing, shape),
                )
              }
              Box(
                Modifier
                  .size(Theme.sizes.swatch)
                  .background(swatchColor(option), shape)
                  .border(Theme.borders.thin, colors.outline, shape),
              )
            }
          }
        }
      }
    }
  }
}

@Preview
@Composable
private fun SwatchPickerPreview() {
  Theme {
    val colors = Theme.colors
    val options = remember(colors) { listOf(colors.primary, colors.secondary, colors.highlight, colors.danger) }
    var value by remember { mutableStateOf(options[1]) }
    Box(Modifier.background(colors.ground).padding(Theme.spacing.md)) {
      SwatchPicker(
        value = value,
        onValueChange = { value = it },
        options = options,
        swatchColor = { it },
        swatchDescription = { "Colour" },
      )
    }
  }
}
