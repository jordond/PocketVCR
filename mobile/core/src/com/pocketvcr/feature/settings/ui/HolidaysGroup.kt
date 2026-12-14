package com.pocketvcr.feature.settings.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.holiday.SnowCap
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.settings.ui.components.SettingsGroup
import com.pocketvcr.feature.settings.ui.components.SwitchRow
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.settings_group_holidays
import com.pocketvcr.resources.settings_holiday_theme
import com.pocketvcr.resources.settings_holiday_theme_note_off
import com.pocketvcr.resources.settings_holiday_theme_note_on
import com.pocketvcr.resources.settings_holiday_until
import dev.stateholder.dispatcher.Dispatcher
import org.jetbrains.compose.resources.stringResource

/**
 * Shows the holiday theme's switch, in season only. Off holds until Dec 1, and the note says so.
 */
@Composable
internal fun HolidaysGroup(
  on: Boolean,
  dispatcher: Dispatcher<SettingsAction>,
  modifier: Modifier = Modifier,
) {
  Box(modifier) {
    SettingsGroup(
      heading = Res.string.settings_group_holidays,
      color = SleeveColor.Teal,
      icon = Icons.Snowflake,
      trailing = stringResource(Res.string.settings_holiday_until),
    ) {
      SwitchRow(
        label = Res.string.settings_holiday_theme,
        checked = on,
        onCheckedChange = { dispatcher(SettingsAction.SetHolidayTheme(it)) },
        note = if (on) Res.string.settings_holiday_theme_note_on else Res.string.settings_holiday_theme_note_off,
      )
    }
    SnowCap(Modifier.matchParentSize(), width = Theme.sizes.snowCapCard, start = Theme.spacing.xs)
  }
}

private class HolidaysGroupProvider : PreviewParameterProvider<Boolean> {
  override val values = sequenceOf(true, false)
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun HolidaysGroupPreview(
  @PreviewParameter(HolidaysGroupProvider::class) on: Boolean,
) {
  PreviewTheme(Ground.Counter, fillWindow = false, holiday = on) {
    HolidaysGroup(on = on, dispatcher = {})
  }
}

@LargeTextPreview
@Composable
private fun HolidaysGroupLargeTextPreview() {
  PreviewTheme(Ground.Counter, fillWindow = false, holiday = true) {
    HolidaysGroup(on = true, dispatcher = {})
  }
}
