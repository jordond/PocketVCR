package com.pocketvcr.feature.settings.ui.internal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.analytics.AnalyticsStatus
import com.pocketvcr.core.model.app.ServerAddress
import com.pocketvcr.core.model.config.InstallId
import com.pocketvcr.core.model.config.SyncOutcome
import com.pocketvcr.core.model.holiday.HolidaySeasonOverride
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.membership.StandingPreset
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackKind
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.store.item
import com.pocketvcr.core.model.tape.TapeCase
import com.pocketvcr.core.platform.billing.BillingEnvironment
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.foundation.GroundSurface
import com.pocketvcr.designsystem.kit.foundation.Separator
import com.pocketvcr.designsystem.kit.layout.scrollUnderBars
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarHostState
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarMessage
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarProvider
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.settings.ui.components.ActionRow
import com.pocketvcr.feature.settings.ui.components.SettingsGroup
import com.pocketvcr.feature.settings.ui.components.StackedRow
import com.pocketvcr.feature.settings.ui.components.SwitchRow
import com.pocketvcr.feature.settings.ui.previewCardHolder
import com.pocketvcr.feature.settings.ui.rememberClipboardWriter
import com.pocketvcr.navigation.AppNavigator
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.internal_case_every_tape
import com.pocketvcr.resources.internal_case_every_tape_note
import com.pocketvcr.resources.internal_copy_diagnostics
import com.pocketvcr.resources.internal_crash_reports_off
import com.pocketvcr.resources.internal_diagnostics_copied
import com.pocketvcr.resources.internal_first_launch_replays
import com.pocketvcr.resources.internal_flyers_forgotten
import com.pocketvcr.resources.internal_group_membership
import com.pocketvcr.resources.internal_group_purchases
import com.pocketvcr.resources.internal_group_tools
import com.pocketvcr.resources.internal_install_id_copied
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
import com.pocketvcr.resources.internal_server_not_an_address
import com.pocketvcr.resources.internal_settings_reset
import com.pocketvcr.resources.internal_sleeve_every_tape
import com.pocketvcr.resources.internal_tapes_cased
import com.pocketvcr.resources.internal_tapes_sleeved
import com.pocketvcr.resources.internal_test_event_sent
import com.pocketvcr.resources.internal_test_store
import com.pocketvcr.resources.internal_test_store_note
import com.pocketvcr.resources.internal_title
import com.pocketvcr.resources.internal_usage_counts_id_copied
import com.pocketvcr.ui.copy.label
import com.pocketvcr.ui.print.ScreenHeader
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

@Composable
internal fun InternalSettingsScreen(
  navigator: AppNavigator,
  model: InternalSettingsModel = metroViewModel(),
) {
  val state by model.collectAsState()
  val snackbars = remember { SnackbarHostState() }
  val clipboardWriter = rememberClipboardWriter(snackbars)

  HandleEvents(model) { event ->
    when (event) {
      is InternalSettingsModel.Event.Done -> {
        snackbars.show(SnackbarMessage(text = getString(event.notice.message)))
      }
      is InternalSettingsModel.Event.Copy -> {
        clipboardWriter.copy(event.text, event.notice.message)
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
        is InternalSettingsAction.UseHolidaySeason -> {
          model.useHolidaySeason(action.override)
        }
        InternalSettingsAction.FetchNow -> {
          model.fetchNow()
        }
        is InternalSettingsAction.ChooseServer -> {
          model.chooseServer(action.typed)
        }
        InternalSettingsAction.CopyInstallId -> {
          model.copyInstallId()
        }
        InternalSettingsAction.ResetSettings -> {
          model.resetSettings()
        }
        InternalSettingsAction.ReplayFirstLaunch -> {
          model.replayFirstLaunch()
        }
        is InternalSettingsAction.PutEveryTapeIn -> {
          model.putEveryTapeIn(action.case)
        }
        InternalSettingsAction.CopyDiagnostics -> {
          model.copyDiagnostics()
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
          model.copyAnalyticsId()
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
      billingEnvironment = state.billingEnvironment,
      storeDisplay = state.storeDisplay,
      server = state.server,
      crashReportsInDebugBuilds = state.crashReportsInDebugBuilds,
      usageCounts = state.usageCounts,
      debugBuild = state.debugBuild,
      holidaySeason = state.holidaySeason,
      dispatcher = dispatcher,
    )
  }
}

private val InternalSettingsModel.Notice.message: StringResource
  get() =
    when (this) {
      InternalSettingsModel.Notice.SettingsReset -> Res.string.internal_settings_reset
      InternalSettingsModel.Notice.FirstLaunchReplays -> Res.string.internal_first_launch_replays
      InternalSettingsModel.Notice.TapesCased -> Res.string.internal_tapes_cased
      InternalSettingsModel.Notice.TapesSleeved -> Res.string.internal_tapes_sleeved
      InternalSettingsModel.Notice.FlyersForgotten -> Res.string.internal_flyers_forgotten
      InternalSettingsModel.Notice.ServerNotAnAddress -> Res.string.internal_server_not_an_address
      InternalSettingsModel.Notice.TestEventSent -> Res.string.internal_test_event_sent
      InternalSettingsModel.Notice.CrashReportsOff -> Res.string.internal_crash_reports_off
      InternalSettingsModel.Notice.InstallIdCopied -> Res.string.internal_install_id_copied
      InternalSettingsModel.Notice.AnalyticsIdCopied -> Res.string.internal_usage_counts_id_copied
      InternalSettingsModel.Notice.DiagnosticsCopied -> Res.string.internal_diagnostics_copied
    }

/**
 * With [overriding] off the rows show the store's answer, and changing one starts an override from it.
 */
@Composable
internal fun InternalSettingsScreen(
  standing: Standing,
  overriding: Boolean,
  billingEnvironment: BillingEnvironment?,
  storeDisplay: StoreDisplayPreset?,
  server: ServerState?,
  dispatcher: Dispatcher<InternalSettingsAction>,
  modifier: Modifier = Modifier,
  crashReportsInDebugBuilds: Boolean? = null,
  usageCounts: InternalSettingsModel.UsageCountsState? = null,
  debugBuild: Boolean = true,
  holidaySeason: HolidaySeasonOverride? = null,
) {
  GroundSurface(Ground.Counter, modifier = modifier.fillMaxSize()) {
    Column(
      modifier =
        Modifier
          .scrollUnderBars(rememberScrollState())
          .padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl),
    ) {
      ScreenHeader(Res.string.internal_title, onBack = dispatcher.rememberRelay(InternalSettingsAction.Back))
      SettingsGroup(Res.string.internal_group_purchases, bandColor(0)) {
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
        if (billingEnvironment != null) {
          Separator()
          SwitchRow(
            label = Res.string.internal_test_store,
            checked = billingEnvironment == BillingEnvironment.Test,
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
      SettingsGroup(Res.string.internal_group_tools, bandColor(3 + PackKind.entries.size)) {
        if (holidaySeason != null) {
          HolidaySeasonRow(holidaySeason, dispatcher)
          Separator()
        }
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
        if (debugBuild) {
          ActionRow(
            label = Res.string.internal_case_every_tape,
            onClick = dispatcher.rememberRelay(InternalSettingsAction.PutEveryTapeIn(TapeCase.Clamshell)),
            note = Res.string.internal_case_every_tape_note,
          )
          Separator()
          ActionRow(
            label = Res.string.internal_sleeve_every_tape,
            onClick = dispatcher.rememberRelay(InternalSettingsAction.PutEveryTapeIn(TapeCase.Sleeve)),
          )
          Separator()
        }
        ActionRow(
          label = Res.string.internal_copy_diagnostics,
          onClick = dispatcher.rememberRelay(InternalSettingsAction.CopyDiagnostics),
        )
      }
    }
  }
}

private fun bandColor(index: Int): SleeveColor = SleeveColor.entries[index % SleeveColor.entries.size]

private val MembershipItems: List<StoreItem> = listOf(StoreItem.Card, StoreItem.OwnTheStore)

private val StandingPreset.label: StringResource
  get() =
    when (this) {
      StandingPreset.Guest -> Res.string.internal_preset_guest
      StandingPreset.Member -> Res.string.internal_preset_member
      StandingPreset.Owner -> Res.string.internal_preset_owner
    }

private class PreviewInternalSettings(
  val standing: Standing = Standing(),
  val overriding: Boolean = false,
  val billingEnvironment: BillingEnvironment? = BillingEnvironment.Test,
  val storeDisplay: StoreDisplayPreset? = StoreDisplayPreset.Default,
  val server: ServerState? = ServerState(),
  val crashReportsInDebugBuilds: Boolean? = true,
  val usageCounts: InternalSettingsModel.UsageCountsState? =
    InternalSettingsModel.UsageCountsState(
      inDebugBuilds = true,
      status = AnalyticsStatus(id = "a1b2c3", queued = 3, sent = 12),
    ),
  val debugBuild: Boolean = true,
  val holidaySeason: HolidaySeasonOverride? = HolidaySeasonOverride.Auto,
)

private class InternalSettingsProvider : PreviewParameterProvider<PreviewInternalSettings> {
  override val values =
    sequenceOf(
      PreviewInternalSettings(),
      PreviewInternalSettings(
        standing = previewCardHolder().copy(holds = setOf(StoreItem.OfPack(Pack.Betamax))),
        overriding = true,
        billingEnvironment = BillingEnvironment.Platform,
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
      PreviewInternalSettings(server = ServerState(installId = InstallIdRead.Failed)),
      PreviewInternalSettings(
        billingEnvironment = null,
        storeDisplay = null,
        server = null,
        crashReportsInDebugBuilds = null,
        usageCounts = null,
        debugBuild = false,
        holidaySeason = null,
      ),
    )
}

@Composable
private fun InternalSettingsScreenOf(preview: PreviewInternalSettings) {
  PreviewTheme(Ground.Counter) {
    InternalSettingsScreen(
      standing = preview.standing,
      overriding = preview.overriding,
      billingEnvironment = preview.billingEnvironment,
      storeDisplay = preview.storeDisplay,
      server = preview.server,
      dispatcher = {},
      crashReportsInDebugBuilds = preview.crashReportsInDebugBuilds,
      usageCounts = preview.usageCounts,
      debugBuild = preview.debugBuild,
      holidaySeason = preview.holidaySeason,
    )
  }
}

@WindowPreviews
@Composable
private fun InternalSettingsScreenPreview(
  @PreviewParameter(InternalSettingsProvider::class) preview: PreviewInternalSettings,
) {
  InternalSettingsScreenOf(preview)
}

@LargeTextPreview
@Composable
private fun InternalSettingsScreenLargeTextPreview() {
  InternalSettingsScreenOf(PreviewInternalSettings())
}
