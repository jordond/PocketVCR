package com.pocketvcr.feature.settings.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.store.AppUserId
import com.pocketvcr.core.platform.app.AppListing
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.foundation.Separator
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.settings.ui.components.ActionRow
import com.pocketvcr.feature.settings.ui.components.SettingsGroup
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
import com.pocketvcr.resources.settings_source_code
import com.pocketvcr.resources.settings_source_code_note
import com.pocketvcr.resources.settings_support_id
import com.pocketvcr.resources.settings_terms
import com.pocketvcr.resources.settings_usage_counts
import com.pocketvcr.resources.settings_usage_counts_note
import com.pocketvcr.resources.settings_version
import com.pocketvcr.resources.settings_version_development
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun AboutGroup(
  version: String?,
  internalAvailable: Boolean,
  appListing: AppListing?,
  supportId: AppUserId?,
  crashReports: Boolean?,
  usageCounts: Boolean?,
  licencesShown: Boolean,
  dispatcher: Dispatcher<SettingsAction>,
  modifier: Modifier = Modifier,
) {
  SettingsGroup(Res.string.settings_group_about, SleeveColor.Yellow, Icons.Info, modifier) {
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
    if (appListing != null) {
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
    ActionRow(
      label = Res.string.settings_source_code,
      onClick = dispatcher.rememberRelay(SettingsAction.OpenSourceCode),
      note = Res.string.settings_source_code_note,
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

// The ID is too long to sit beside its label, so it goes under it, and the whole row copies it.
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

private class PreviewAboutGroup(
  val version: String? = "1.0.0",
  val internalAvailable: Boolean = false,
  val appListing: AppListing? = AppListing.Pending,
  val supportId: AppUserId? = AppUserId("\$RCAnonymousID:7f3c2a91d05e4b6c8a1f9e2d3b4c5a6f"),
  val switches: Boolean? = true,
  val licencesShown: Boolean = false,
)

private class AboutGroupProvider : PreviewParameterProvider<PreviewAboutGroup> {
  override val values =
    sequenceOf(
      PreviewAboutGroup(),
      PreviewAboutGroup(switches = false, licencesShown = true),
      PreviewAboutGroup(version = null, internalAvailable = true),
      PreviewAboutGroup(version = null, appListing = null, supportId = null, switches = null),
    )
}

@Composable
private fun AboutGroupOf(about: PreviewAboutGroup) {
  PreviewTheme(Ground.Counter, fillWindow = false) {
    AboutGroup(
      version = about.version,
      internalAvailable = about.internalAvailable,
      appListing = about.appListing,
      supportId = about.supportId,
      crashReports = about.switches,
      usageCounts = about.switches,
      licencesShown = about.licencesShown,
      dispatcher = {},
    )
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun AboutGroupPreview(
  @PreviewParameter(AboutGroupProvider::class) about: PreviewAboutGroup,
) {
  AboutGroupOf(about)
}

@LargeTextPreview
@Composable
private fun AboutGroupLargeTextPreview() {
  AboutGroupOf(PreviewAboutGroup())
}
