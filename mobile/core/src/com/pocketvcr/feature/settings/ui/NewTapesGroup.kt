package com.pocketvcr.feature.settings.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.look.TapeSpeed
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.foundation.Separator
import com.pocketvcr.designsystem.kit.input.SegmentedControl
import com.pocketvcr.designsystem.kit.input.Slider
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.settings.ui.components.SettingsGroup
import com.pocketvcr.feature.settings.ui.components.StackedRow
import com.pocketvcr.feature.settings.ui.components.SwitchRow
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.picture_wear_fresh
import com.pocketvcr.resources.picture_wear_worn
import com.pocketvcr.resources.settings_group_new_tapes
import com.pocketvcr.resources.settings_tape_speed
import com.pocketvcr.resources.settings_tv_glass
import com.pocketvcr.resources.settings_wear
import com.pocketvcr.ui.copy.osd
import dev.stateholder.dispatcher.Dispatcher
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun NewTapesGroup(
  tapeSpeed: TapeSpeed,
  wear: Float,
  tvGlass: Boolean,
  dispatcher: Dispatcher<SettingsAction>,
  modifier: Modifier = Modifier,
) {
  SettingsGroup(Res.string.settings_group_new_tapes, SleeveColor.Teal, Icons.Cassette, modifier) {
    StackedRow(Res.string.settings_tape_speed) {
      SegmentedControl(
        value = tapeSpeed,
        onValueChange = { dispatcher(SettingsAction.SetTapeSpeed(it)) },
        options = TapeSpeed.entries,
        modifier = Modifier.fillMaxWidth(),
        label = { stringResource(it.osd) },
      )
    }
    Separator()
    StackedRow(Res.string.settings_wear) {
      Slider(
        value = wear,
        onValueChange = { dispatcher(SettingsAction.SetWear(it)) },
        modifier = Modifier.fillMaxWidth(),
        contentDescription = stringResource(Res.string.settings_wear),
      )
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(Res.string.picture_wear_fresh, style = Theme.typography.caption)
        Text(Res.string.picture_wear_worn, style = Theme.typography.caption)
      }
    }
    Separator()
    SwitchRow(
      label = Res.string.settings_tv_glass,
      checked = tvGlass,
      onCheckedChange = { dispatcher(SettingsAction.SetTvGlass(it)) },
    )
  }
}

private class NewTapesGroupProvider : PreviewParameterProvider<TapeSpeed> {
  override val values = TapeSpeed.entries.asSequence()
}

@Composable
private fun NewTapesGroupOf(speed: TapeSpeed) {
  PreviewTheme(Ground.Counter, fillWindow = false) {
    NewTapesGroup(
      tapeSpeed = speed,
      wear = if (speed == TapeSpeed.entries.first()) 0f else 0.9f,
      tvGlass = speed == TapeSpeed.entries.first(),
      dispatcher = {},
    )
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun NewTapesGroupPreview(
  @PreviewParameter(NewTapesGroupProvider::class) speed: TapeSpeed,
) {
  NewTapesGroupOf(speed)
}

@LargeTextPreview
@Composable
private fun NewTapesGroupLargeTextPreview() {
  NewTapesGroupOf(TapeSpeed.entries.first())
}
