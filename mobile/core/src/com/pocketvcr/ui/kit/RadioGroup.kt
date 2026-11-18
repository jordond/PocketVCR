package com.pocketvcr.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.composeunstyled.SelectedIndicator
import com.composeunstyled.UnstyledRadioButton
import com.composeunstyled.UnstyledRadioGroup
import com.pocketvcr.ui.theme.Theme

@Composable
fun <T> RadioGroup(
  value: T?,
  onValueChange: (T) -> Unit,
  options: List<T>,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  contentDescription: String? = null,
  divided: Boolean = false,
  /** A control at the end of an option's row. It sits outside the option, so tapping it does not pick it. */
  trailing: (@Composable (T) -> Unit)? = null,
  label: @Composable (T) -> String,
) {
  val colors = Theme.colors
  val shape = Theme.shapes.circle

  UnstyledRadioGroup(
    value = value,
    onValueChange = onValueChange,
    modifier = modifier,
    accessibilityLabel = contentDescription,
  ) {
    Column {
      options.forEachIndexed { index, option ->
        key(option) {
          // In a card the options are rows of it: each as wide as the card, with a rule between.
          if (divided && index > 0) Separator()
          Row(
            modifier = if (divided) Modifier.fillMaxWidth() else Modifier,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            UnstyledRadioButton(
              value = option,
              modifier =
                Modifier
                  .heightIn(min = Theme.sizes.touchTarget)
                  .then(if (divided) Modifier.weight(1f).padding(horizontal = Theme.spacing.md) else Modifier),
              enabled = enabled,
            ) {
              Row(
                modifier = Modifier.heightIn(min = Theme.sizes.touchTarget),
                horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(
                  modifier =
                    Modifier
                      .size(Theme.sizes.radio)
                      .background(colors.surface, shape)
                      .border(
                        Theme.borders.regular,
                        if (enabled) colors.outline else colors.contentMuted,
                        shape,
                      ),
                  contentAlignment = Alignment.Center,
                ) {
                  SelectedIndicator {
                    Box(
                      Modifier
                        .size(Theme.sizes.radioDot)
                        .background(
                          if (enabled) colors.primary else colors.contentMuted,
                          shape,
                        ),
                    )
                  }
                }
                Text(
                  label(option),
                  color = if (enabled) colors.content else colors.contentMuted,
                )
              }
            }
            if (trailing != null) {
              // In a card the control keeps the card's side gutter and some room above and below, so it
              // never runs to the row's edges or onto the rules between rows.
              Box(
                if (divided) {
                  Modifier.padding(
                    end = Theme.spacing.md,
                    top = Theme.spacing.xs,
                    bottom = Theme.spacing.xs,
                  )
                } else {
                  Modifier
                },
              ) { trailing(option) }
            }
          }
        }
      }
    }
  }
}

private class RadioGroupEnabledProvider : PreviewParameterProvider<Boolean> {
  override val values = sequenceOf(true, false)
}

@Preview
@Composable
private fun RadioGroupPreview(
  @PreviewParameter(RadioGroupEnabledProvider::class) enabled: Boolean,
) {
  Theme {
    val options = remember { listOf("None", "Play and counter", "Date stamp") }
    var value by remember { mutableStateOf(options[1]) }
    Box(Modifier.background(Theme.colors.ground).padding(Theme.spacing.md)) {
      RadioGroup(
        value = value,
        onValueChange = { value = it },
        options = options,
        enabled = enabled,
      ) { it }
    }
  }
}
