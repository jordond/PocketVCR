package com.pocketvcr.feature.settings.ui.internal

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.core.model.analytics.AnalyticsStatus
import com.pocketvcr.core.model.holiday.HolidaySeasonOverride
import com.pocketvcr.core.model.membership.ItemHolding
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.membership.holdingOf
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.designsystem.kit.foundation.Separator
import com.pocketvcr.designsystem.kit.input.RadioGroup
import com.pocketvcr.designsystem.kit.input.SegmentedControl
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.feature.settings.ui.components.ActionRow
import com.pocketvcr.feature.settings.ui.components.SettingsGroup
import com.pocketvcr.feature.settings.ui.components.StackedRow
import com.pocketvcr.feature.settings.ui.components.SwitchRow
import com.pocketvcr.feature.settings.ui.components.ValueRow
import com.pocketvcr.feature.settings.ui.previewCardHolder
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.internal_crash_now
import com.pocketvcr.resources.internal_crash_now_note
import com.pocketvcr.resources.internal_crash_reports_in_debug
import com.pocketvcr.resources.internal_crash_reports_in_debug_note
import com.pocketvcr.resources.internal_forget_flyers
import com.pocketvcr.resources.internal_forget_flyers_note
import com.pocketvcr.resources.internal_group_crash_reports
import com.pocketvcr.resources.internal_group_purchases
import com.pocketvcr.resources.internal_group_store_display
import com.pocketvcr.resources.internal_group_usage_counts
import com.pocketvcr.resources.internal_holding_not_owned
import com.pocketvcr.resources.internal_holding_on_hold
import com.pocketvcr.resources.internal_holding_owned
import com.pocketvcr.resources.internal_holiday_season
import com.pocketvcr.resources.internal_holiday_season_auto
import com.pocketvcr.resources.internal_holiday_season_in
import com.pocketvcr.resources.internal_holiday_season_out
import com.pocketvcr.resources.internal_send_test_event
import com.pocketvcr.resources.internal_store_display_copy_offer
import com.pocketvcr.resources.internal_store_display_default
import com.pocketvcr.resources.internal_store_display_off
import com.pocketvcr.resources.internal_store_display_pack_flyer
import com.pocketvcr.resources.internal_store_display_preset
import com.pocketvcr.resources.internal_usage_counts_id
import com.pocketvcr.resources.internal_usage_counts_in_debug
import com.pocketvcr.resources.internal_usage_counts_in_debug_note
import com.pocketvcr.resources.internal_usage_counts_last_error
import com.pocketvcr.resources.internal_usage_counts_no_id
import com.pocketvcr.resources.internal_usage_counts_send_now
import com.pocketvcr.resources.internal_usage_counts_status
import com.pocketvcr.resources.internal_usage_counts_status_value
import com.pocketvcr.resources.store_card_name
import com.pocketvcr.resources.store_own_title
import com.pocketvcr.ui.copy.bundleTitle
import com.pocketvcr.ui.copy.title
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberRelay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Development builds send nothing to Sentry until [inDebugBuilds] is on.
 */
@Composable
internal fun CrashReportsGroup(
  inDebugBuilds: Boolean,
  color: SleeveColor,
  dispatcher: Dispatcher<InternalSettingsAction>,
  modifier: Modifier = Modifier,
) {
  SettingsGroup(Res.string.internal_group_crash_reports, color, modifier = modifier) {
    SwitchRow(
      label = Res.string.internal_crash_reports_in_debug,
      checked = inDebugBuilds,
      onCheckedChange = { dispatcher(InternalSettingsAction.SetCrashReportsInDebugBuilds(it)) },
      note = Res.string.internal_crash_reports_in_debug_note,
    )
    Separator()
    ActionRow(
      label = Res.string.internal_send_test_event,
      onClick = dispatcher.rememberRelay(InternalSettingsAction.SendTestEvent),
    )
    Separator()
    ActionRow(
      label = Res.string.internal_crash_now,
      onClick = dispatcher.rememberRelay(InternalSettingsAction.CrashNow),
      note = Res.string.internal_crash_now_note,
    )
  }
}

@Composable
internal fun UsageCountsGroup(
  counts: InternalSettingsModel.UsageCountsState,
  debugBuild: Boolean,
  color: SleeveColor,
  dispatcher: Dispatcher<InternalSettingsAction>,
  modifier: Modifier = Modifier,
) {
  val status = counts.status
  SettingsGroup(Res.string.internal_group_usage_counts, color, modifier = modifier) {
    if (debugBuild) {
      SwitchRow(
        label = Res.string.internal_usage_counts_in_debug,
        checked = counts.inDebugBuilds,
        onCheckedChange = { dispatcher(InternalSettingsAction.SetUsageCountsInDebugBuilds(it)) },
        note = Res.string.internal_usage_counts_in_debug_note,
      )
      Separator()
    }
    ValueRow(
      label = Res.string.internal_usage_counts_id,
      value = status.id ?: stringResource(Res.string.internal_usage_counts_no_id),
      onClick = dispatcher.rememberRelay(InternalSettingsAction.CopyAnalyticsId).takeIf { status.id != null },
    )
    Separator()
    ValueRow(
      label = Res.string.internal_usage_counts_status,
      value = stringResource(Res.string.internal_usage_counts_status_value, status.queued, status.sent, status.dropped),
    )
    status.lastError?.let { error ->
      Separator()
      ValueRow(label = Res.string.internal_usage_counts_last_error, value = error)
    }
    Separator()
    ActionRow(
      label = Res.string.internal_usage_counts_send_now,
      onClick = dispatcher.rememberRelay(InternalSettingsAction.SendUsageCountsNow),
    )
  }
}

@Composable
internal fun StoreDisplayGroup(
  preset: StoreDisplayPreset,
  server: ServerState?,
  color: SleeveColor,
  dispatcher: Dispatcher<InternalSettingsAction>,
  modifier: Modifier = Modifier,
) {
  SettingsGroup(Res.string.internal_group_store_display, color, modifier = modifier) {
    StackedRow(Res.string.internal_store_display_preset) {
      val description = stringResource(Res.string.internal_store_display_preset)
      RadioGroup(
        value = preset,
        onValueChange = { dispatcher(InternalSettingsAction.UseStoreDisplay(it)) },
        options = StoreDisplayPreset.entries,
        modifier = Modifier.fillMaxWidth(),
        contentDescription = description,
        label = { stringResource(it.label) },
      )
    }
    Separator()
    if (server != null) {
      ServerRows(server, dispatcher)
      Separator()
    }
    ActionRow(
      label = Res.string.internal_forget_flyers,
      onClick = dispatcher.rememberRelay(InternalSettingsAction.ForgetFlyers),
      note = Res.string.internal_forget_flyers_note,
    )
  }
}

/**
 * Forces the holiday season for the run, so the theme can be checked out of season.
 */
@Composable
internal fun HolidaySeasonRow(
  season: HolidaySeasonOverride,
  dispatcher: Dispatcher<InternalSettingsAction>,
) {
  StackedRow(Res.string.internal_holiday_season) {
    val description = stringResource(Res.string.internal_holiday_season)
    RadioGroup(
      value = season,
      onValueChange = { dispatcher(InternalSettingsAction.UseHolidaySeason(it)) },
      options = HolidaySeasonOverride.entries,
      modifier = Modifier.fillMaxWidth(),
      contentDescription = description,
      label = { stringResource(it.label) },
    )
  }
}

@Composable
internal fun ItemGroup(
  heading: StringResource,
  color: SleeveColor,
  items: List<StoreItem>,
  standing: Standing,
  dispatcher: Dispatcher<InternalSettingsAction>,
  modifier: Modifier = Modifier,
) {
  SettingsGroup(heading, color, modifier = modifier) {
    items.forEachIndexed { index, item ->
      if (index > 0) Separator()
      StackedRow(item.label) {
        SegmentedControl(
          value = standing.holdingOf(item),
          onValueChange = { dispatcher(InternalSettingsAction.SetHolding(item, it)) },
          options = ItemHolding.entries,
          modifier = Modifier.fillMaxWidth(),
          label = { stringResource(it.label) },
        )
      }
    }
  }
}

private val StoreItem.label: StringResource
  get() =
    when (this) {
      StoreItem.Card -> Res.string.store_card_name
      StoreItem.OwnTheStore -> Res.string.store_own_title
      is StoreItem.Bundle -> kind.bundleTitle
      is StoreItem.OfPack -> pack.title
    }

private val StoreDisplayPreset.label: StringResource
  get() =
    when (this) {
      StoreDisplayPreset.Default -> Res.string.internal_store_display_default
      StoreDisplayPreset.PackFlyer -> Res.string.internal_store_display_pack_flyer
      StoreDisplayPreset.CopyOfferOwnTheStore -> Res.string.internal_store_display_copy_offer
      StoreDisplayPreset.EverythingOff -> Res.string.internal_store_display_off
    }

private val HolidaySeasonOverride.label: StringResource
  get() =
    when (this) {
      HolidaySeasonOverride.Auto -> Res.string.internal_holiday_season_auto
      HolidaySeasonOverride.InSeason -> Res.string.internal_holiday_season_in
      HolidaySeasonOverride.OutOfSeason -> Res.string.internal_holiday_season_out
    }

private val ItemHolding.label: StringResource
  get() =
    when (this) {
      ItemHolding.NotOwned -> Res.string.internal_holding_not_owned
      ItemHolding.OnHold -> Res.string.internal_holding_on_hold
      ItemHolding.Owned -> Res.string.internal_holding_owned
    }

@Composable
private fun PurchasesGroup() {
  PreviewTheme(Ground.Counter, fillWindow = false) {
    ItemGroup(
      heading = Res.string.internal_group_purchases,
      color = SleeveColor.Teal,
      items = listOf(StoreItem.Card, StoreItem.OfPack(Pack.Betamax), StoreItem.OwnTheStore),
      standing = previewCardHolder().copy(holds = setOf(StoreItem.OfPack(Pack.Betamax))),
      dispatcher = {},
    )
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun ItemGroupPreview() {
  PurchasesGroup()
}

@LargeTextPreview
@Composable
private fun ItemGroupLargeTextPreview() {
  PurchasesGroup()
}

@Preview(widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.PhoneHeight)
@Composable
private fun StoreDisplayGroupPreview() {
  PreviewTheme(Ground.Counter, fillWindow = false) {
    StoreDisplayGroup(
      preset = StoreDisplayPreset.PackFlyer,
      server = ServerState(syncedAt = "2026-11-21 09:05", installId = InstallIdRead.Failed),
      color = SleeveColor.Orange,
      dispatcher = {},
    )
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun CrashReportsGroupPreview() {
  PreviewTheme(Ground.Counter, fillWindow = false) {
    CrashReportsGroup(inDebugBuilds = true, color = SleeveColor.Lime, dispatcher = {
    })
  }
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun UsageCountsGroupPreview() {
  PreviewTheme(Ground.Counter, fillWindow = false) {
    UsageCountsGroup(
      counts =
        InternalSettingsModel.UsageCountsState(
          inDebugBuilds = true,
          status = AnalyticsStatus(id = "a1b2c3", queued = 3, sent = 12, dropped = 1, lastError = "timeout"),
        ),
      debugBuild = true,
      color = SleeveColor.Yellow,
      dispatcher = {},
    )
  }
}
