package com.pocketvcr.designsystem.kit.input

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.composeunstyled.SelectedIndicator
import com.composeunstyled.UnstyledRadioButton
import com.composeunstyled.UnstyledRadioGroup
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme

@Composable
internal fun <T> SwatchPicker(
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

private class PreviewSwatchPicker(
  val picked: SleeveColor? = SleeveColor.Teal,
  val ground: Ground = Ground.Paper,
)

private class SwatchPickerProvider : PreviewParameterProvider<PreviewSwatchPicker> {
  override val values =
    sequenceOf(
      PreviewSwatchPicker(),
      PreviewSwatchPicker(picked = null),
      PreviewSwatchPicker(ground = Ground.Night),
      PreviewSwatchPicker(ground = Ground.Counter),
    )
}

@Preview
@Composable
private fun SwatchPickerPreview(
  @PreviewParameter(SwatchPickerProvider::class) picker: PreviewSwatchPicker,
) {
  PreviewTheme(picker.ground, fillWindow = false) {
    var value by remember { mutableStateOf(picker.picked) }
    SwatchPicker(
      value = value,
      onValueChange = { value = it },
      options = SleeveColor.entries,
      swatchColor = { it.fill },
      swatchDescription = { it.name },
    )
  }
}
