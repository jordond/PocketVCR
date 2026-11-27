package com.pocketvcr.feature.settings.ui.internal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.domain.config.InstallId
import com.pocketvcr.core.domain.config.ServerAddress
import com.pocketvcr.core.domain.config.SyncOutcome
import com.pocketvcr.core.domain.membership.ItemHolding
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.StandingPreset
import com.pocketvcr.core.domain.membership.holdingOf
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PackKind
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.core.domain.store.item
import com.pocketvcr.core.platform.billing.BillingStore
import com.pocketvcr.core.platform.clipboard.setText
import com.pocketvcr.feature.settings.ui.components.ActionRow
import com.pocketvcr.feature.settings.ui.components.Group
import com.pocketvcr.feature.settings.ui.components.StackedRow
import com.pocketvcr.feature.settings.ui.components.SwitchRow
import com.pocketvcr.feature.settings.ui.components.ValueRow
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_back
import com.pocketvcr.resources.internal_copy_diagnostics
import com.pocketvcr.resources.internal_crash_now
import com.pocketvcr.resources.internal_crash_now_note
import com.pocketvcr.resources.internal_crash_reports_in_debug
import com.pocketvcr.resources.internal_crash_reports_in_debug_note
import com.pocketvcr.resources.internal_crash_reports_off
import com.pocketvcr.resources.internal_diagnostics_copied
import com.pocketvcr.resources.internal_first_launch_replays
import com.pocketvcr.resources.internal_flyers_forgotten
import com.pocketvcr.resources.internal_forget_flyers
import com.pocketvcr.resources.internal_forget_flyers_note
import com.pocketvcr.resources.internal_group_crash_reports
import com.pocketvcr.resources.internal_group_membership
import com.pocketvcr.resources.internal_group_purchases
import com.pocketvcr.resources.internal_group_store_display
import com.pocketvcr.resources.internal_group_tools
import com.pocketvcr.resources.internal_group_usage_counts
import com.pocketvcr.resources.internal_holding_not_owned
import com.pocketvcr.resources.internal_holding_on_hold
import com.pocketvcr.resources.internal_holding_owned
import com.pocketvcr.resources.internal_install_id_copied
import com.pocketvcr.resources.internal_kit_gallery
import com.pocketvcr.resources.internal_override
import com.pocketvcr.resources.internal_override_note
import com.pocketvcr.resources.internal_preset
import com.pocketvcr.resources.internal_preset_guest
import com.pocketvcr.resources.internal_preset_member
import com.pocketvcr.resources.internal_preset_owner
import com.pocketvcr.resources.internal_replay_first_launch
import com.pocketvcr.resources.internal_replay_first_launch_note
import com.pocketvcr.resources.internal_reset_settings
import com.pocketvcr.resources.internal_reset_settings_note
import com.pocketvcr.resources.internal_send_test_event
import com.pocketvcr.resources.internal_server_not_an_address
import com.pocketvcr.resources.internal_settings_reset
import com.pocketvcr.resources.internal_store_display_copy_offer
import com.pocketvcr.resources.internal_store_display_default
import com.pocketvcr.resources.internal_store_display_off
import com.pocketvcr.resources.internal_store_display_pack_flyer
import com.pocketvcr.resources.internal_store_display_preset
import com.pocketvcr.resources.internal_test_event_sent
import com.pocketvcr.resources.internal_test_store
import com.pocketvcr.resources.internal_test_store_note
import com.pocketvcr.resources.internal_title
import com.pocketvcr.resources.internal_usage_counts_id
import com.pocketvcr.resources.internal_usage_counts_id_copied
import com.pocketvcr.resources.internal_usage_counts_in_debug
import com.pocketvcr.resources.internal_usage_counts_in_debug_note
import com.pocketvcr.resources.internal_usage_counts_last_error
import com.pocketvcr.resources.internal_usage_counts_no_id
import com.pocketvcr.resources.internal_usage_counts_send_now
import com.pocketvcr.resources.internal_usage_counts_status
import com.pocketvcr.resources.internal_usage_counts_status_value
import com.pocketvcr.resources.store_card_name
import com.pocketvcr.resources.store_own_title
import com.pocketvcr.ui.components.ColourBar
import com.pocketvcr.ui.components.bundleTitle
import com.pocketvcr.ui.components.label
import com.pocketvcr.ui.components.title
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonSize
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.RadioGroup
import com.pocketvcr.ui.kit.ScreenTitle
import com.pocketvcr.ui.kit.SegmentedControl
import com.pocketvcr.ui.kit.Separator
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.scrollUnderBars
import com.pocketvcr.ui.kit.snackbar.SnackbarHostState
import com.pocketvcr.ui.kit.snackbar.SnackbarMessage
import com.pocketvcr.ui.kit.snackbar.SnackbarProvider
import com.pocketvcr.ui.locals.LocalAppNavigator
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun InternalSettingsScreen(model: InternalSettingsModel = metroViewModel()) {
  val navigator = LocalAppNavigator.current
  val state by model.collectAsState()
  val clipboard = LocalClipboard.current
  val scope = rememberCoroutineScope()
  val snackbars = remember { SnackbarHostState() }
  val settingsReset = stringResource(Res.string.internal_settings_reset)
  val firstLaunchReplays = stringResource(Res.string.internal_first_launch_replays)
  val diagnosticsCopied = stringResource(Res.string.internal_diagnostics_copied)
  val installIdCopied = stringResource(Res.string.internal_install_id_copied)
  val flyersForgotten = stringResource(Res.string.internal_flyers_forgotten)
  val serverNotAnAddress = stringResource(Res.string.internal_server_not_an_address)
  val testEventSent = stringResource(Res.string.internal_test_event_sent)
  val crashReportsOff = stringResource(Res.string.internal_crash_reports_off)
  val analyticsIdCopied = stringResource(Res.string.internal_usage_counts_id_copied)

  HandleEvents(model) { event ->
    when (event) {
      is InternalSettingsModel.Event.Done -> {
        snackbars.show(
          SnackbarMessage(
            text =
              when (event.notice) {
                InternalSettingsModel.Notice.SettingsReset -> settingsReset
                InternalSettingsModel.Notice.FirstLaunchReplays -> firstLaunchReplays
                InternalSettingsModel.Notice.FlyersForgotten -> flyersForgotten
                InternalSettingsModel.Notice.ServerNotAnAddress -> serverNotAnAddress
                InternalSettingsModel.Notice.TestEventSent -> testEventSent
                InternalSettingsModel.Notice.CrashReportsOff -> crashReportsOff
              },
          ),
        )
      }
    }
  }

  val dispatcher =
    rememberDispatcher<InternalSettingsAction> { action ->
      when (action) {
        InternalSettingsAction.Back -> {
          navigator.back()
        }
        is InternalSettingsAction.SetOverriding -> {
          model.setOverriding(action.on)
        }
        is InternalSettingsAction.SetTestStore -> {
          model.setTestStore(action.on)
        }
        is InternalSettingsAction.UsePreset -> {
          model.usePreset(action.preset)
        }
        is InternalSettingsAction.SetHolding -> {
          model.setHolding(action.item, action.holding)
        }
        is InternalSettingsAction.UseStoreDisplay -> {
          model.useStoreDisplay(action.preset)
        }
        InternalSettingsAction.ForgetFlyers -> {
          model.forgetFlyers()
        }
        InternalSettingsAction.FetchNow -> {
          model.fetchNow()
        }
        is InternalSettingsAction.ChooseServer -> {
          model.chooseServer(action.typed)
        }
        InternalSettingsAction.CopyInstallId -> {
          val read = state.server?.installId
          if (read is InstallIdRead.Read) {
            scope.launch {
              clipboard.setText(read.id.value)
              snackbars.show(SnackbarMessage(text = installIdCopied))
            }
          }
        }
        InternalSettingsAction.OpenGallery -> {
          navigator.toKitGallery()
        }
        InternalSettingsAction.ResetSettings -> {
          model.resetSettings()
        }
        InternalSettingsAction.ReplayFirstLaunch -> {
          model.replayFirstLaunch()
        }
        InternalSettingsAction.CopyDiagnostics -> {
          scope.launch {
            clipboard.setText(model.diagnostics())
            snackbars.show(SnackbarMessage(text = diagnosticsCopied))
          }
        }
        is InternalSettingsAction.SetCrashReportsInDebugBuilds -> {
          model.setCrashReportsInDebugBuilds(action.on)
        }
        InternalSettingsAction.SendTestEvent -> {
          model.sendTestEvent()
        }
        is InternalSettingsAction.SetUsageCountsInDebugBuilds -> {
          model.setUsageCountsInDebugBuilds(action.on)
        }
        InternalSettingsAction.SendUsageCountsNow -> {
          model.sendUsageCountsNow()
        }
        InternalSettingsAction.CopyAnalyticsId -> {
          val id =
            model.state.value.usageCounts
              ?.status
              ?.id
          if (id != null) {
            scope.launch {
              clipboard.setText(id)
              snackbars.show(SnackbarMessage(text = analyticsIdCopied))
            }
          }
        }
        InternalSettingsAction.CrashNow -> {
          error("Crash now, from the internal settings")
        }
      }
    }

  SnackbarProvider(modifier = Modifier.fillMaxSize(), state = snackbars) {
    InternalSettingsScreen(
      standing = state.standing,
      overriding = state.overriding,
      billingStore = state.billingStore,
      storeDisplay = state.storeDisplay,
      server = state.server,
      crashReportsInDebugBuilds = state.crashReportsInDebugBuilds,
      usageCounts = state.usageCounts,
      debugBuild = model.debugBuild,
      dispatcher = dispatcher,
    )
  }
}

/**
 * The internal settings: what is owned, item by item, and the tools of a development
 * build. [standing] is what the app goes by, so with [overriding] off the rows show the store's
 * answer, and changing one starts an override from it.
 */
@Composable
internal fun InternalSettingsScreen(
  standing: Standing,
  overriding: Boolean,
  billingStore: BillingStore?,
  storeDisplay: StoreDisplayPreset?,
  server: ServerState?,
  dispatcher: Dispatcher<InternalSettingsAction>,
  modifier: Modifier = Modifier,
  crashReportsInDebugBuilds: Boolean? = null,
  usageCounts: InternalSettingsModel.UsageCountsState? = null,
  debugBuild: Boolean = true,
) {
  Ground(Ground.Counter, modifier = modifier.fillMaxSize()) {
    Column(
      modifier =
        Modifier
          .scrollUnderBars(rememberScrollState())
          .padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            icon = Icons.Back,
            contentDescription = stringResource(Res.string.action_back),
            onClick = dispatcher.rememberRelay(InternalSettingsAction.Back),
            elevation = Theme.elevation.sm,
          )
          ScreenTitle(Res.string.internal_title)
        }
        ColourBar()
      }
      Group(Res.string.internal_group_purchases, bandColor(0)) {
        SwitchRow(
          label = Res.string.internal_override,
          checked = overriding,
          onCheckedChange = { dispatcher(InternalSettingsAction.SetOverriding(it)) },
          note = Res.string.internal_override_note,
        )
        Separator()
        StackedRow(Res.string.internal_preset) {
          Row(horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
            StandingPreset.entries.forEach { preset ->
              Button(
                text = preset.label,
                onClick = dispatcher.rememberRelay(InternalSettingsAction.UsePreset(preset)),
                variant = ButtonVariant.Outline,
                size = ButtonSize.Small,
              )
            }
          }
        }
        if (billingStore != null) {
          Separator()
          SwitchRow(
            label = Res.string.internal_test_store,
            checked = billingStore == BillingStore.Test,
            onCheckedChange = { dispatcher(InternalSettingsAction.SetTestStore(it)) },
            note = Res.string.internal_test_store_note,
          )
        }
      }
      ItemGroup(
        heading = Res.string.internal_group_membership,
        color = bandColor(1),
        items = MembershipItems,
        standing = standing,
        dispatcher = dispatcher,
      )
      PackKind.entries.forEachIndexed { index, kind ->
        ItemGroup(
          heading = kind.label,
          color = bandColor(2 + index),
          items = remember(kind) { listOf(StoreItem.Bundle(kind)) + Pack.of(kind).mapNotNull { it.item } },
          standing = standing,
          dispatcher = dispatcher,
        )
      }
      storeDisplay?.let { StoreDisplayGroup(it, server, bandColor(2 + PackKind.entries.size), dispatcher) }
      crashReportsInDebugBuilds?.let { CrashReportsGroup(it, bandColor(4 + PackKind.entries.size), dispatcher) }
      usageCounts?.let { UsageCountsGroup(it, debugBuild, bandColor(5 + PackKind.entries.size), dispatcher) }
      Group(Res.string.internal_group_tools, bandColor(3 + PackKind.entries.size)) {
        ActionRow(
          label = Res.string.internal_kit_gallery,
          onClick = dispatcher.rememberRelay(InternalSettingsAction.OpenGallery),
        )
        Separator()
        ActionRow(
          label = Res.string.internal_reset_settings,
          onClick = dispatcher.rememberRelay(InternalSettingsAction.ResetSettings),
          note = Res.string.internal_reset_settings_note,
        )
        Separator()
        ActionRow(
          label = Res.string.internal_replay_first_launch,
          onClick = dispatcher.rememberRelay(InternalSettingsAction.ReplayFirstLaunch),
          note = Res.string.internal_replay_first_launch_note,
        )
        Separator()
        ActionRow(
          label = Res.string.internal_copy_diagnostics,
          onClick = dispatcher.rememberRelay(InternalSettingsAction.CopyDiagnostics),
        )
      }
    }
  }
}

/** Development builds send nothing to Sentry until [inDebugBuilds] is on. */
@Composable
private fun CrashReportsGroup(
  inDebugBuilds: Boolean,
  color: SleeveColor,
  dispatcher: Dispatcher<InternalSettingsAction>,
) {
  Group(Res.string.internal_group_crash_reports, color) {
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

/**
 * The usage counts' pipeline: whether this build counts, the analytics ID, what is queued and
 * what was sent and dropped since launch, and a way to send now.
 */
@Composable
private fun UsageCountsGroup(
  counts: InternalSettingsModel.UsageCountsState,
  debugBuild: Boolean,
  color: SleeveColor,
  dispatcher: Dispatcher<InternalSettingsAction>,
) {
  val status = counts.status
  Group(Res.string.internal_group_usage_counts, color) {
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

/** The band of the group at [index], in rotation so that no two neighbours match. */
private fun bandColor(index: Int): SleeveColor = SleeveColor.entries[index % SleeveColor.entries.size]

private val MembershipItems: List<StoreItem> = listOf(StoreItem.Card, StoreItem.OwnTheStore)

/**
 * Development builds only: a display document to preview in place of the stored one, the server's
 * last answer and which server is asked, and the flyers put away.
 */
@Composable
private fun StoreDisplayGroup(
  preset: StoreDisplayPreset,
  server: ServerState?,
  color: SleeveColor,
  dispatcher: Dispatcher<InternalSettingsAction>,
) {
  Group(Res.string.internal_group_store_display, color) {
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

@Composable
private fun ItemGroup(
  heading: StringResource,
  color: SleeveColor,
  items: List<StoreItem>,
  standing: Standing,
  dispatcher: Dispatcher<InternalSettingsAction>,
) {
  Group(heading, color) {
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

private val StandingPreset.label: StringResource
  get() =
    when (this) {
      StandingPreset.Guest -> Res.string.internal_preset_guest
      StandingPreset.Member -> Res.string.internal_preset_member
      StandingPreset.Owner -> Res.string.internal_preset_owner
    }

private val StoreDisplayPreset.label: StringResource
  get() =
    when (this) {
      StoreDisplayPreset.Default -> Res.string.internal_store_display_default
      StoreDisplayPreset.PackFlyer -> Res.string.internal_store_display_pack_flyer
      StoreDisplayPreset.CopyOfferOwnTheStore -> Res.string.internal_store_display_copy_offer
      StoreDisplayPreset.EverythingOff -> Res.string.internal_store_display_off
    }

private val ItemHolding.label: StringResource
  get() =
    when (this) {
      ItemHolding.NotOwned -> Res.string.internal_holding_not_owned
      ItemHolding.OnHold -> Res.string.internal_holding_on_hold
      ItemHolding.Owned -> Res.string.internal_holding_owned
    }

private class PreviewInternal(
  val standing: Standing = Standing(),
  val overriding: Boolean = false,
  val billingStore: BillingStore? = BillingStore.Test,
  val storeDisplay: StoreDisplayPreset? = StoreDisplayPreset.Default,
  val server: ServerState? = ServerState(),
)

private class InternalProvider : PreviewParameterProvider<PreviewInternal> {
  override val values =
    sequenceOf(
      PreviewInternal(),
      PreviewInternal(
        standing =
          Standing(
            hasCard = true,
            memberSince = LocalDate(2026, 11, 14),
            holds = setOf(StoreItem.OfPack(Pack.Betamax)),
          ),
        overriding = true,
        billingStore = BillingStore.Platform,
        storeDisplay = StoreDisplayPreset.PackFlyer,
        server =
          ServerState(
            chosen = ServerAddress.parse("https://worker.example.com"),
            syncedAt = "2026-11-21 09:05",
            last = SyncOutcome.NotModified,
            document = prettyDocument("""{"schema":1,"store":{"placements":{},"promos":[]}}"""),
            installId = InstallIdRead.Read(InstallId("3f2b8c1e-7a4d-4e9b-9c61-0d5a2e8f4b17")),
          ),
      ),
      PreviewInternal(billingStore = null, storeDisplay = null, server = null),
    )
}

@Preview(heightDp = 2400)
@Composable
private fun InternalSettingsScreenPreview(
  @PreviewParameter(InternalProvider::class) preview: PreviewInternal,
) {
  Theme {
    InternalSettingsScreen(
      standing = preview.standing,
      overriding = preview.overriding,
      billingStore = preview.billingStore,
      storeDisplay = preview.storeDisplay,
      server = preview.server,
      dispatcher = {},
    )
  }
}
