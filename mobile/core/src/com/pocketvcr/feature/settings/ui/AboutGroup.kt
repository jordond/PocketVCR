package com.pocketvcr.feature.settings.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import com.pocketvcr.core.domain.store.AppUserId
import com.pocketvcr.core.platform.app.StoreListing
import com.pocketvcr.feature.settings.ui.components.ActionRow
import com.pocketvcr.feature.settings.ui.components.Group
import com.pocketvcr.feature.settings.ui.components.SwitchRow
import com.pocketvcr.feature.settings.ui.components.ValueRow
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.settings_crash_reports
import com.pocketvcr.resources.settings_crash_reports_note
import com.pocketvcr.resources.settings_delete_data
import com.pocketvcr.resources.settings_delete_data_note
import com.pocketvcr.resources.settings_group_about
import com.pocketvcr.resources.settings_licences
import com.pocketvcr.resources.settings_privacy_policy
import com.pocketvcr.resources.settings_rate
import com.pocketvcr.resources.settings_show_intro
import com.pocketvcr.resources.settings_support_id
import com.pocketvcr.resources.settings_terms
import com.pocketvcr.resources.settings_usage_counts
import com.pocketvcr.resources.settings_usage_counts_note
import com.pocketvcr.resources.settings_version
import com.pocketvcr.resources.settings_version_development
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Separator
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun AboutGroup(
  version: String?,
  internalAvailable: Boolean,
  storeListing: StoreListing?,
  supportId: AppUserId?,
  crashReports: Boolean?,
  usageCounts: Boolean?,
  licencesShown: Boolean,
  dispatcher: Dispatcher<SettingsAction>,
) {
  Group(Res.string.settings_group_about, SleeveColor.Yellow, Icons.Info) {
    if (version != null || internalAvailable) {
      ValueRow(
        label = Res.string.settings_version,
        onClick = dispatcher.rememberRelay(SettingsAction.ShowInternal).takeIf { internalAvailable },
      ) {
        Tag(
          text = version ?: stringResource(Res.string.settings_version_development),
          tiltDegrees = VersionTilt,
        )
      }
      Separator()
    }
    ActionRow(Res.string.settings_show_intro, onClick = dispatcher.rememberRelay(SettingsAction.ShowIntro))
    if (storeListing != null) {
      Separator()
      ActionRow(Res.string.settings_rate, onClick = dispatcher.rememberRelay(SettingsAction.RateApp))
    }
    Separator()
    ActionRow(
      label = Res.string.settings_licences,
      onClick = dispatcher.rememberRelay(SettingsAction.ShowLicences),
      picked = licencesShown,
    )
    Separator()
    ActionRow(Res.string.settings_privacy_policy, onClick = dispatcher.rememberRelay(SettingsAction.OpenPrivacyPolicy))
    Separator()
    ActionRow(Res.string.settings_terms, onClick = dispatcher.rememberRelay(SettingsAction.OpenTerms))
    if (crashReports != null) {
      Separator()
      SwitchRow(
        label = Res.string.settings_crash_reports,
        checked = crashReports,
        onCheckedChange = { dispatcher(SettingsAction.SetCrashReports(it)) },
        note = Res.string.settings_crash_reports_note,
      )
    }
    if (usageCounts != null) {
      Separator()
      SwitchRow(
        label = Res.string.settings_usage_counts,
        checked = usageCounts,
        onCheckedChange = { dispatcher(SettingsAction.SetUsageCounts(it)) },
        note = Res.string.settings_usage_counts_note,
      )
    }
    if (supportId != null) {
      Separator()
      SupportIdRow(supportId, onClick = dispatcher.rememberRelay(SettingsAction.CopySupportId))
    }
    Separator()
    ActionRow(
      label = Res.string.settings_delete_data,
      onClick = dispatcher.rememberRelay(SettingsAction.RequestDataDeletion),
      note = Res.string.settings_delete_data_note,
    )
  }
}

private const val VersionTilt = -3f

/** The ID is too long to sit beside its label, so it goes under it, and the whole row copies it. */
@Composable
private fun SupportIdRow(
  id: AppUserId,
  onClick: () -> Unit,
) {
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .clickable(role = Role.Button, onClick = onClick)
        .padding(Theme.spacing.md),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
  ) {
    Text(Res.string.settings_support_id, style = Theme.typography.bodyLarge)
    Text(id.value, style = Theme.typography.readoutSmall)
  }
}
