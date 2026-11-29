package com.pocketvcr.feature.library.ui.label.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.store.PackChoice
import com.pocketvcr.core.model.tape.sleeve.Sleeve
import com.pocketvcr.core.model.tape.sleeve.SleeveStyle
import com.pocketvcr.designsystem.kit.layout.ScrollingRow
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.library.ui.label.LabelMakerAction
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.label_style
import com.pocketvcr.resources.label_style_action
import com.pocketvcr.resources.label_style_description
import com.pocketvcr.resources.label_style_horror
import com.pocketvcr.resources.label_style_plain
import com.pocketvcr.resources.label_style_priced
import com.pocketvcr.resources.label_style_unpriced
import com.pocketvcr.resources.label_style_wedding
import com.pocketvcr.resources.label_style_workout
import com.pocketvcr.ui.sleeve.SleeveSwatch
import com.pocketvcr.ui.sleeve.color
import dev.stateholder.dispatcher.Dispatcher
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun StylePicker(
  style: SleeveStyle,
  sleeve: Sleeve,
  styles: List<PackChoice<SleeveStyle>>,
  dispatcher: Dispatcher<LabelMakerAction>,
  modifier: Modifier = Modifier,
) {
  Column(modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
    Text(Res.string.label_style, style = Theme.typography.caption)
    ScrollingRow(modifier = Modifier.selectableGroup()) {
      styles.forEach { choice ->
        val name = stringResource(choice.value.label)
        SleeveSwatch(
          style = choice.value,
          color = sleeve.color,
          name = name,
          description =
            when {
              choice.usable -> stringResource(Res.string.label_style_description, name)
              choice.price != null -> stringResource(Res.string.label_style_priced, name, choice.price.formatted)
              else -> stringResource(Res.string.label_style_unpriced, name)
            },
          selected = choice.value == style,
          onClick = { dispatcher(LabelMakerAction.SetStyle(choice.value)) },
          price = choice.price?.formatted,
        )
      }
    }
  }
}

private val SleeveStyle.label: StringResource
  get() =
    when (this) {
      SleeveStyle.Plain -> Res.string.label_style_plain
      SleeveStyle.Horror -> Res.string.label_style_horror
      SleeveStyle.Action -> Res.string.label_style_action
      SleeveStyle.Workout -> Res.string.label_style_workout
      SleeveStyle.Wedding -> Res.string.label_style_wedding
    }

// A guest who owns the horror pack, with the rest for sale.
private fun previewStyles() =
  SleeveStyle.entries.map {
    PackChoice(
      it,
      usable = it <= SleeveStyle.Horror,
      price =
        DisplayPrice("$0.99").takeIf { _ ->
          it >
            SleeveStyle.Horror
        },
    )
  }

private class StylePickerProvider : PreviewParameterProvider<SleeveStyle> {
  override val values = sequenceOf(SleeveStyle.Plain, SleeveStyle.Horror)
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun StylePickerPreview(
  @PreviewParameter(StylePickerProvider::class) style: SleeveStyle,
) {
  PreviewTheme(ground = Ground.Night, fillWindow = false) {
    StylePicker(style, Sleeve.Magenta, previewStyles(), dispatcher = {})
  }
}

@LargeTextPreview
@Composable
private fun StylePickerLargeTextPreview() {
  PreviewTheme(ground = Ground.Night, fillWindow = false) {
    StylePicker(
      SleeveStyle.Plain,
      Sleeve.Teal,
      previewStyles(),
      dispatcher = {},
    )
  }
}
