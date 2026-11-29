package com.pocketvcr.feature.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.foundation.Separator
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.feature.settings.ui.components.SettingsGroup
import com.pocketvcr.feature.settings.ui.components.SwitchRow
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.settings_auto_play
import com.pocketvcr.resources.settings_auto_rewind
import com.pocketvcr.resources.settings_auto_rewind_note
import com.pocketvcr.resources.settings_deck_sounds
import com.pocketvcr.resources.settings_group_deck
import com.pocketvcr.resources.settings_vibration
import dev.stateholder.dispatcher.Dispatcher

@Composable
internal fun DeckGroup(
  autoPlay: Boolean,
  autoRewind: Boolean,
  deckSounds: Boolean,
  vibration: Boolean,
  soundAvailable: Boolean,
  vibrationAvailable: Boolean,
  dispatcher: Dispatcher<SettingsAction>,
  modifier: Modifier = Modifier,
) {
  SettingsGroup(Res.string.settings_group_deck, SleeveColor.Magenta, Icons.Deck, modifier) {
    SwitchRow(
      label = Res.string.settings_auto_play,
      checked = autoPlay,
      onCheckedChange = { dispatcher(SettingsAction.SetAutoPlay(it)) },
    )
    Separator()
    SwitchRow(
      label = Res.string.settings_auto_rewind,
      checked = autoRewind,
      onCheckedChange = { dispatcher(SettingsAction.SetAutoRewind(it)) },
      note = Res.string.settings_auto_rewind_note,
    )
    if (soundAvailable) {
      Separator()
      SwitchRow(
        label = Res.string.settings_deck_sounds,
        checked = deckSounds,
        onCheckedChange = { dispatcher(SettingsAction.SetDeckSounds(it)) },
      )
    }
    if (vibrationAvailable) {
      Separator()
      SwitchRow(
        label = Res.string.settings_vibration,
        checked = vibration,
        onCheckedChange = { dispatcher(SettingsAction.SetVibration(it)) },
      )
    }
  }
}

private class DeckGroupProvider : PreviewParameterProvider<Boolean?> {
  override val values = sequenceOf(true, false, null)
}

@Composable
private fun DeckGroupOf(on: Boolean?) {
  PreviewTheme(Ground.Counter, fillWindow = false) {
    DeckGroup(
      autoPlay = on ?: true,
      autoRewind = on ?: true,
      deckSounds = on ?: true,
      vibration = on ?: true,
      soundAvailable = on != null,
      vibrationAvailable = on != null,
      dispatcher = {},
    )
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun DeckGroupPreview(
  @PreviewParameter(DeckGroupProvider::class) on: Boolean?,
) {
  DeckGroupOf(on)
}

@LargeTextPreview
@Composable
private fun DeckGroupLargeTextPreview() {
  DeckGroupOf(true)
}
