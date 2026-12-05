package com.pocketvcr.feature.export.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.composeunstyled.TextInput
import com.composeunstyled.UnstyledTextField
import com.pocketvcr.core.model.export.OwnTitle
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.export.ui.ExportAction
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.export_own_title
import com.pocketvcr.resources.export_own_title_count
import com.pocketvcr.resources.export_own_title_hint
import com.pocketvcr.ui.hardware.HardwareColors
import dev.stateholder.dispatcher.Dispatcher
import org.jetbrains.compose.resources.stringResource

private val TitleSize = 26.dp
private val CountSize = 18.dp
private val ShadowOffset = 2.dp
private const val SelectionAlpha = 0.4f
private const val HintAlpha = 0.5f

/**
 * Types the own title on the tape's blue screen in its on-screen letters, so it reads as the copy will, with the
 * count of letters the picture holds at its end. Cleans the text as it is typed. Stops a title from growing past what
 * fits, but leaves alone one that fit before the picture got narrower: the copy cuts that.
 */
@Composable
internal fun ScreenTitleField(
  title: String,
  capacity: Int,
  dispatcher: Dispatcher<ExportAction>,
  modifier: Modifier = Modifier,
) {
  val field = rememberTextFieldState(title)
  val fits by rememberUpdatedState(capacity)
  LaunchedEffect(field) {
    var kept = field.text.toString()
    snapshotFlow { field.text.toString() }.collect { text ->
      val cleaned = OwnTitle.typing(text).take(maxOf(fits, kept.length))
      if (cleaned != text) {
        field.edit { replace(0, length, cleaned) }
      } else {
        kept = text
        dispatcher(ExportAction.SetOwnTitle(text))
      }
    }
  }

  val interactionSource = remember { MutableInteractionSource() }
  val focused by interactionSource.collectIsFocusedAsState()
  val colors = Theme.colors
  val shape = Theme.shapes.sm
  val label = stringResource(Res.string.export_own_title)
  // On-screen text is sized by the picture, so it keeps its size under large text.
  val density = LocalDensity.current
  val osd =
    Theme.typography.osd.copy(
      color = HardwareColors.osd,
      lineHeight = TextUnit.Unspecified,
      shadow = Shadow(HardwareColors.osdShadow, with(density) { Offset(ShadowOffset.toPx(), ShadowOffset.toPx()) }),
    )
  val titleStyle = osd.copy(fontSize = with(density) { TitleSize.toPx().toSp() })
  val countStyle = osd.copy(fontSize = with(density) { CountSize.toPx().toSp() })
  val length = field.text.length
  val count = stringResource(Res.string.export_own_title_count, length, capacity)

  Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
    Text(label, style = Theme.typography.label)
    UnstyledTextField(
      state = field,
      modifier = Modifier.fillMaxWidth(),
      accessibilityLabel = label,
      cursorBrush = SolidColor(HardwareColors.osd),
      selectionColors =
        TextSelectionColors(
          handleColor = HardwareColors.osd,
          backgroundColor = HardwareColors.osd.copy(alpha = SelectionAlpha),
        ),
      textStyle = titleStyle,
      textColor = HardwareColors.osd,
      lineLimits = TextFieldLineLimits.SingleLine,
      keyboardOptions =
        KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false),
      interactionSource = interactionSource,
    ) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(min = Theme.sizes.controlLarge)
            .clip(shape)
            .background(HardwareColors.blueScreen, shape)
            .border(Theme.borders.regular, if (focused) colors.focusRing else colors.outline, shape)
            .padding(horizontal = Theme.spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
          TextInput(
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
              Text(
                stringResource(Res.string.export_own_title_hint),
                color = HardwareColors.osd.copy(alpha = HintAlpha),
                style = titleStyle,
                maxLines = 1,
              )
            },
          )
        }
        Text(
          "$length/$capacity",
          modifier = Modifier.clearAndSetSemantics { contentDescription = count },
          style = countStyle,
          maxLines = 1,
        )
      }
    }
  }
}

private class TitleProvider : PreviewParameterProvider<Pair<String, Int>> {
  override val values =
    sequenceOf(
      "" to 38,
      "SUMMER '94" to 38,
      "GRANDMA'S 80TH AT THE LAKE HOUSE 1994" to 38,
      "GRANDMA'S 80TH AT THE LAKE" to 12,
    )
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun ScreenTitleFieldPreview(
  @PreviewParameter(TitleProvider::class) title: Pair<String, Int>,
) {
  PreviewTheme(fillWindow = false) {
    ScreenTitleField(title.first, title.second, dispatcher = {})
  }
}

@LargeTextPreview
@Composable
private fun ScreenTitleFieldLargeTextPreview(
  @PreviewParameter(TitleProvider::class) title: Pair<String, Int>,
) = ScreenTitleFieldPreview(title)
