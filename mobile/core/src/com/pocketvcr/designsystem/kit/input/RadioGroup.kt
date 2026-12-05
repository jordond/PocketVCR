package com.pocketvcr.designsystem.kit.input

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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.composeunstyled.SelectedIndicator
import com.composeunstyled.UnstyledRadioButton
import com.composeunstyled.UnstyledRadioGroup
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.kit.foundation.Separator
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme

/**
 * [trailing] sits outside the option, so tapping it does not pick it. An option in [locked] keeps its place but is
 * muted and cannot be picked: a tap on it goes to [onLockedClick], and it is announced as [lockedDescription] gives
 * for its label.
 */
@Composable
internal fun <T> RadioGroup(
  value: T?,
  onValueChange: (T) -> Unit,
  options: List<T>,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  contentDescription: String? = null,
  divided: Boolean = false,
  locked: Set<T> = emptySet(),
  onLockedClick: (T) -> Unit = {},
  lockedDescription: @Composable (String) -> String = { it },
  trailing: (@Composable (T) -> Unit)? = null,
  label: @Composable (T) -> String,
) {
  val colors = Theme.colors
  val shape = Theme.shapes.circle

  UnstyledRadioGroup(
    value = value,
    onValueChange = { if (it in locked) onLockedClick(it) else onValueChange(it) },
    modifier = modifier,
    accessibilityLabel = contentDescription,
  ) {
    Column {
      options.forEachIndexed { index, option ->
        key(option) {
          val active = enabled && option !in locked
          val said = if (option in locked) lockedDescription(label(option)) else null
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
                modifier =
                  Modifier
                    .heightIn(min = Theme.sizes.touchTarget)
                    .then(
                      if (said !=
                        null
                      ) {
                        Modifier.clearAndSetSemantics { this.contentDescription = said }
                      } else {
                        Modifier
                      },
                    ),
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
                        if (active) colors.outline else colors.contentMuted,
                        shape,
                      ),
                  contentAlignment = Alignment.Center,
                ) {
                  SelectedIndicator {
                    Box(
                      Modifier
                        .size(Theme.sizes.radioDot)
                        .background(
                          if (active) colors.primary else colors.contentMuted,
                          shape,
                        ),
                    )
                  }
                }
                Text(
                  label(option),
                  color = if (active) colors.content else colors.contentMuted,
                )
              }
            }
            if (trailing != null) {
              // Keeps the card's gutter and room above and below, off the row's edges and the rules.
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

private class PreviewRadioGroup(
  val enabled: Boolean = true,
  val divided: Boolean = false,
  val trailing: Boolean = false,
  val longLabel: Boolean = false,
  val locked: Boolean = false,
  val ground: Ground = Ground.Paper,
)

private class RadioGroupProvider : PreviewParameterProvider<PreviewRadioGroup> {
  override val values =
    sequenceOf(
      PreviewRadioGroup(),
      PreviewRadioGroup(enabled = false),
      PreviewRadioGroup(divided = true, trailing = true),
      PreviewRadioGroup(longLabel = true),
      PreviewRadioGroup(locked = true, trailing = true),
      PreviewRadioGroup(ground = Ground.Night),
      PreviewRadioGroup(divided = true, ground = Ground.Counter),
    )
}

@Preview
@Composable
private fun RadioGroupPreview(
  @PreviewParameter(RadioGroupProvider::class) group: PreviewRadioGroup,
) {
  PreviewTheme(group.ground, fillWindow = false) {
    val options =
      remember(group) {
        listOf(
          "None",
          "Play and counter",
          if (group.longLabel) "The date and time each video was recorded" else "Date stamp",
          "Your own",
        )
      }
    var value by remember { mutableStateOf(options[1]) }
    RadioGroup(
      value = value,
      onValueChange = { value = it },
      options = options,
      enabled = group.enabled,
      divided = group.divided,
      locked = if (group.locked) setOf(options.last()) else emptySet(),
      trailing =
        if (group.trailing) {
          { Icon(Icons.Chevron, size = Theme.sizes.iconSmall) }
        } else {
          null
        },
    ) { it }
  }
}

@LargeTextPreview
@Composable
private fun RadioGroupLargeTextPreview(
  @PreviewParameter(RadioGroupProvider::class) group: PreviewRadioGroup,
) = RadioGroupPreview(group)
