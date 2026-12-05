package com.pocketvcr.feature.export.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.export.OwnText
import com.pocketvcr.designsystem.kit.input.Switch
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.export.ui.ExportAction
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.export_own_show_date
import com.pocketvcr.resources.export_own_title_note
import dev.stateholder.dispatcher.Dispatcher
import kotlinx.datetime.LocalDateTime
import org.jetbrains.compose.resources.stringResource

/**
 * Sets a member's own title, whether the date shows, and the date and time on the deck clock.
 */
@Composable
internal fun OwnTextControls(
  own: OwnText,
  capacity: Int,
  dispatcher: Dispatcher<ExportAction>,
  modifier: Modifier = Modifier,
) {
  Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
    Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
      ScreenTitleField(own.title.orEmpty(), capacity, dispatcher)
      Text(
        stringResource(Res.string.export_own_title_note),
        color = Theme.colors.contentMuted,
        style = Theme.typography.caption,
      )
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(Res.string.export_own_show_date, modifier = Modifier.weight(1f), style = Theme.typography.label)
      Switch(
        checked = own.showsDate,
        onCheckedChange = { dispatcher(ExportAction.SetOwnShowsDate(it)) },
        contentDescription = stringResource(Res.string.export_own_show_date),
      )
    }
    val at = own.at
    if (own.showsDate && at != null) {
      DeckClock(at, onStep = { field, by -> dispatcher(ExportAction.StepOwnClock(field, by)) })
    }
  }
}

private class OwnTextProvider : PreviewParameterProvider<OwnText> {
  override val values =
    sequenceOf(
      OwnText(title = "SUMMER '94", at = LocalDateTime(1994, 6, 14, 15, 32)),
      OwnText(title = "", at = LocalDateTime(1994, 6, 14, 15, 32), showsDate = false),
    )
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun OwnTextControlsPreview(
  @PreviewParameter(OwnTextProvider::class) own: OwnText,
) {
  PreviewTheme(fillWindow = false) {
    OwnTextControls(own, capacity = 12, dispatcher = {})
  }
}

@LargeTextPreview
@Composable
private fun OwnTextControlsLargeTextPreview(
  @PreviewParameter(OwnTextProvider::class) own: OwnText,
) = OwnTextControlsPreview(own)
