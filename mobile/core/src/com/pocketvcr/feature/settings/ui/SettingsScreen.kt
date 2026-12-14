package com.pocketvcr.feature.settings.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.pocketvcr.core.model.appicon.AppIcon
import com.pocketvcr.core.model.look.TapeSpeed
import com.pocketvcr.core.model.membership.RestoreNotice
import com.pocketvcr.core.model.membership.RestoreState
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.settings.AppSettings
import com.pocketvcr.core.model.settings.DeckStyle
import com.pocketvcr.core.model.store.AppUserId
import com.pocketvcr.core.platform.app.AppListing
import com.pocketvcr.core.platform.library.rememberVideoLibraryPermission
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.foundation.GroundSurface
import com.pocketvcr.designsystem.kit.foundation.Separator
import com.pocketvcr.designsystem.kit.holiday.HolidayLights
import com.pocketvcr.designsystem.kit.holiday.HolidayLightsSize
import com.pocketvcr.designsystem.kit.holiday.holidayLightsRoom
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
import com.pocketvcr.feature.settings.ui.appicon.label
import com.pocketvcr.feature.settings.ui.components.ActionRow
import com.pocketvcr.feature.settings.ui.components.SettingsGroup
import com.pocketvcr.feature.settings.ui.components.ValueRow
import com.pocketvcr.navigation.AppNavigator
import com.pocketvcr.navigation.LicencesRoute
import com.pocketvcr.navigation.LocalSplitPane
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.restore_done
import com.pocketvcr.resources.settings_app_icon
import com.pocketvcr.resources.settings_choose_videos
import com.pocketvcr.resources.settings_clear_shelf
import com.pocketvcr.resources.settings_clear_shelf_running
import com.pocketvcr.resources.settings_deck
import com.pocketvcr.resources.settings_group_look
import com.pocketvcr.resources.settings_group_store
import com.pocketvcr.resources.settings_group_videos
import com.pocketvcr.resources.settings_restore
import com.pocketvcr.resources.settings_title
import com.pocketvcr.ui.copy.title
import com.pocketvcr.ui.print.ScreenHeader
import com.pocketvcr.ui.store.RestoreNoticeDialog
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SettingsScreen(
  navigator: AppNavigator,
  model: SettingsModel = metroViewModel(),
) {
  val state by model.collectAsState()

  val permission = rememberVideoLibraryPermission(model::refreshAccess)

  LifecycleResumeEffect(model) {
    model.refreshAccess()
    model.refreshAppIcon()
    onPauseOrDispose {}
  }

  val snackbars = remember { SnackbarHostState() }
  val effects = rememberSettingsEffects(snackbars)

  HandleEvents(model) { event ->
    when (event) {
      SettingsModel.Event.Restored -> snackbars.show(SnackbarMessage(text = getString(Res.string.restore_done)))
      SettingsModel.Event.ShowIntro -> navigator.toIntro()
      SettingsModel.Event.ShowLicences -> navigator.toLicences()
      SettingsModel.Event.OpenStore -> navigator.toStore()
      is SettingsModel.Event.Open -> effects.open(event.link)
      is SettingsModel.Event.Rate -> effects.rate(event.listing)
      is SettingsModel.Event.CopySupportId -> effects.copySupportId(event.id)
      is SettingsModel.Event.RequestDataDeletion -> effects.requestDataDeletion(event.id)
    }
  }

  val dispatcher =
    rememberDispatcher<SettingsAction> { action ->
      when (action) {
        SettingsAction.Back -> navigator.back()
        is SettingsAction.SetAutoPlay -> model.setAutoPlay(action.on)
        is SettingsAction.SetAutoRewind -> model.setAutoRewind(action.on)
        is SettingsAction.SetTapeSpeed -> model.setTapeSpeed(action.speed)
        is SettingsAction.SetWear -> model.setWear(action.wear)
        is SettingsAction.SetTvGlass -> model.setTvGlass(action.on)
        is SettingsAction.SetDeckSounds -> model.setDeckSounds(action.on)
        is SettingsAction.SetVibration -> model.setVibration(action.on)
        is SettingsAction.SetHolidayTheme -> model.setHolidayTheme(action.on)
        is SettingsAction.SetCrashReports -> model.setCrashReports(action.on)
        is SettingsAction.SetUsageCounts -> model.setUsageCounts(action.on)
        SettingsAction.ChooseVideos -> permission.chooseMore()
        SettingsAction.AskToClearShelf -> model.askToClearShelf()
        SettingsAction.ConfirmClearShelf -> model.clearShelf()
        SettingsAction.KeepShelf -> model.keepShelf()
        SettingsAction.ShowIntro -> model.showIntro()
        SettingsAction.ShowLicences -> model.showLicences()
        SettingsAction.ShowAppIcon -> navigator.toAppIcon()
        SettingsAction.ShowDeckStyle -> navigator.toDeckStyle()
        SettingsAction.ShowInternal -> navigator.toInternalSettings()
        SettingsAction.OpenStore -> model.openStore()
        SettingsAction.Restore -> model.restore()
        SettingsAction.DismissRestoreNotice -> model.dismissRestoreNotice()
        SettingsAction.OpenPrivacyPolicy -> model.openPrivacyPolicy()
        SettingsAction.OpenTerms -> model.openTerms()
        SettingsAction.OpenSourceCode -> model.openSourceCode()
        SettingsAction.RateApp -> model.rateApp()
        SettingsAction.CopySupportId -> model.copySupportId()
        SettingsAction.RequestDataDeletion -> model.requestDataDeletion()
      }
    }

  SnackbarProvider(modifier = Modifier.fillMaxSize(), state = snackbars) {
    SettingsScreen(
      autoPlay = state.settings.autoPlay,
      autoRewind = state.settings.autoRewind,
      tapeSpeed = state.settings.tapeSpeed,
      wear = state.settings.wear,
      tvGlass = state.settings.tvGlass,
      deckSounds = state.settings.deckSounds,
      vibration = state.settings.vibration,
      deck = state.settings.deckStyle,
      vibrationAvailable = state.vibrationAvailable,
      soundAvailable = state.soundAvailable,
      chooseVideosShown = state.chooseVideosShown,
      clearShelfShown = state.shelfHasTapes,
      exportRunning = state.exportRunning,
      confirmingClear = state.confirmingClear,
      version = state.version?.value,
      internalAvailable = state.internalAvailable,
      appIcon = state.appIcon,
      store = state.store,
      appListing = state.appListing,
      supportId = state.supportId,
      crashReports = state.crashReports,
      usageCounts = state.usageCounts,
      holiday = state.holiday?.on,
      licencesShown = LocalSplitPane.current?.detail == LicencesRoute,
      dispatcher = dispatcher,
    )
  }
}

/**
 * Beside Licences in a two-pane window the column fills its pane, and [licencesShown] marks its row. A null
 * [holiday] is out of season and hides the Holidays group.
 */
@Composable
internal fun SettingsScreen(
  autoPlay: Boolean,
  autoRewind: Boolean,
  tapeSpeed: TapeSpeed,
  wear: Float,
  tvGlass: Boolean,
  deckSounds: Boolean,
  vibration: Boolean,
  deck: DeckStyle,
  vibrationAvailable: Boolean,
  soundAvailable: Boolean,
  chooseVideosShown: Boolean,
  clearShelfShown: Boolean,
  exportRunning: Boolean,
  confirmingClear: Boolean,
  version: String?,
  internalAvailable: Boolean,
  appIcon: AppIcon?,
  store: SettingsModel.StoreRowState?,
  appListing: AppListing?,
  supportId: AppUserId?,
  crashReports: Boolean?,
  usageCounts: Boolean?,
  licencesShown: Boolean,
  dispatcher: Dispatcher<SettingsAction>,
  modifier: Modifier = Modifier,
  holiday: Boolean? = null,
) {
  val alone = LocalSplitPane.current == null
  val widest = if (alone) Theme.sizes.formMaxWidth + Theme.spacing.screenSide * 2 else Dp.Unspecified
  GroundSurface(Ground.Counter, modifier = modifier.fillMaxSize()) {
    HolidayLights(Modifier.align(Alignment.TopCenter), size = HolidayLightsSize.Tall)
    Column(
      modifier =
        Modifier
          .align(Alignment.TopCenter)
          .widthIn(max = widest)
          .scrollUnderBars(rememberScrollState())
          .paneSides()
          .padding(vertical = Theme.spacing.md),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl),
    ) {
      ScreenHeader(
        Res.string.settings_title,
        onBack = dispatcher.rememberRelay(SettingsAction.Back),
        modifier = Modifier.padding(top = holidayLightsRoom(HolidayLightsSize.Tall)),
      )
      if (store != null) {
        SettingsGroup(Res.string.settings_group_store, SleeveColor.InkSoft, Icons.Card) {
          MembershipRow(store.standing, onClick = dispatcher.rememberRelay(SettingsAction.OpenStore))
          if (!store.standing.isMember) {
            Separator()
            ActionRow(
              label = Res.string.settings_restore,
              onClick = dispatcher.rememberRelay(SettingsAction.Restore),
              enabled = !store.restore.restoring,
            )
          }
        }
      }
      // After the store and before the look, so its teal never sits beside New tapes' teal.
      if (holiday != null) HolidaysGroup(on = holiday, dispatcher = dispatcher)
      SettingsGroup(Res.string.settings_group_look, SleeveColor.Orange, Icons.PictureControls) {
        ValueRow(
          label = Res.string.settings_deck,
          value = stringResource(deck.pack.title),
          onClick = { dispatcher(SettingsAction.ShowDeckStyle) },
        )
        if (appIcon != null) {
          Separator()
          ValueRow(
            label = Res.string.settings_app_icon,
            value = stringResource(appIcon.label),
            onClick = { dispatcher(SettingsAction.ShowAppIcon) },
          )
        }
      }
      DeckGroup(
        autoPlay = autoPlay,
        autoRewind = autoRewind,
        deckSounds = deckSounds,
        vibration = vibration,
        soundAvailable = soundAvailable,
        vibrationAvailable = vibrationAvailable,
        dispatcher = dispatcher,
      )
      NewTapesGroup(tapeSpeed = tapeSpeed, wear = wear, tvGlass = tvGlass, dispatcher = dispatcher)
      if (chooseVideosShown || clearShelfShown) {
        SettingsGroup(Res.string.settings_group_videos, SleeveColor.Lime, Icons.Video) {
          if (chooseVideosShown) {
            ActionRow(Res.string.settings_choose_videos, onClick = { dispatcher(SettingsAction.ChooseVideos) })
          }
          if (chooseVideosShown && clearShelfShown) Separator()
          if (clearShelfShown) {
            ActionRow(
              label = Res.string.settings_clear_shelf,
              onClick = { dispatcher(SettingsAction.AskToClearShelf) },
              danger = true,
              enabled = !exportRunning,
              note = if (exportRunning) Res.string.settings_clear_shelf_running else null,
            )
          }
        }
      }
      AboutGroup(
        version = version,
        internalAvailable = internalAvailable,
        appListing = appListing,
        supportId = supportId,
        crashReports = crashReports,
        usageCounts = usageCounts,
        licencesShown = licencesShown,
        dispatcher = dispatcher,
      )
    }
  }
  ClearShelfDialog(confirmingClear, dispatcher)
  RestoreNoticeDialog(
    notice = store?.restore?.notice,
    onClose = dispatcher.rememberRelay(SettingsAction.DismissRestoreNotice),
    onRetry = dispatcher.rememberRelay(SettingsAction.Restore),
  )
}

private class PreviewSettings(
  val settings: AppSettings = AppSettings(),
  val hardwareAvailable: Boolean = true,
  val chooseVideosShown: Boolean = false,
  val clearShelfShown: Boolean = true,
  val exportRunning: Boolean = false,
  val confirmingClear: Boolean = false,
  val version: String? = "1.0.0",
  val internalAvailable: Boolean = false,
  val appIcon: AppIcon? = AppIcon.Rental,
  val store: SettingsModel.StoreRowState? = SettingsModel.StoreRowState(Standing()),
  val appListing: AppListing? = AppListing.Pending,
  val supportId: AppUserId? = AppUserId("\$RCAnonymousID:7f3c2a91d05e4b6c8a1f9e2d3b4c5a6f"),
  val crashReports: Boolean? = true,
  val usageCounts: Boolean? = true,
  val licencesShown: Boolean = false,
  val holiday: Boolean? = null,
)

private class SettingsProvider : PreviewParameterProvider<PreviewSettings> {
  override val values =
    sequenceOf(
      PreviewSettings(),
      PreviewSettings(
        settings =
          AppSettings(
            autoPlay = false,
            autoRewind = false,
            tapeSpeed = TapeSpeed.EP,
            wear = 0.9f,
            tvGlass = false,
          ),
        chooseVideosShown = true,
        exportRunning = true,
      ),
      PreviewSettings(
        hardwareAvailable = false,
        clearShelfShown = false,
        version = null,
        appIcon = null,
        appListing = null,
        supportId = null,
        crashReports = null,
        usageCounts = null,
      ),
      PreviewSettings(confirmingClear = true),
      PreviewSettings(
        store = SettingsModel.StoreRowState(previewCardHolder()),
      ),
      PreviewSettings(
        store = SettingsModel.StoreRowState(Standing(), RestoreState(notice = RestoreNotice.NothingToRestore)),
      ),
      PreviewSettings(store = null),
      PreviewSettings(version = null, internalAvailable = true),
      PreviewSettings(licencesShown = true),
      PreviewSettings(holiday = true),
      PreviewSettings(holiday = false),
    )
}

@Composable
private fun SettingsScreenOf(preview: PreviewSettings) {
  PreviewTheme(Ground.Counter, holiday = preview.holiday == true) {
    SettingsScreen(
      autoPlay = preview.settings.autoPlay,
      autoRewind = preview.settings.autoRewind,
      tapeSpeed = preview.settings.tapeSpeed,
      wear = preview.settings.wear,
      tvGlass = preview.settings.tvGlass,
      deckSounds = preview.settings.deckSounds,
      vibration = preview.settings.vibration,
      deck = preview.settings.deckStyle,
      vibrationAvailable = preview.hardwareAvailable,
      soundAvailable = preview.hardwareAvailable,
      chooseVideosShown = preview.chooseVideosShown,
      clearShelfShown = preview.clearShelfShown,
      exportRunning = preview.exportRunning,
      confirmingClear = preview.confirmingClear,
      version = preview.version,
      internalAvailable = preview.internalAvailable,
      appIcon = preview.appIcon,
      store = preview.store,
      appListing = preview.appListing,
      supportId = preview.supportId,
      crashReports = preview.crashReports,
      usageCounts = preview.usageCounts,
      licencesShown = preview.licencesShown,
      dispatcher = {},
      holiday = preview.holiday,
    )
  }
}

@WindowPreviews
@Composable
private fun SettingsScreenPreview(
  @PreviewParameter(SettingsProvider::class) preview: PreviewSettings,
) {
  SettingsScreenOf(preview)
}

@LargeTextPreview
@Composable
private fun SettingsScreenLargeTextPreview() {
  SettingsScreenOf(PreviewSettings())
}

@LargeTextPreview
@Composable
private fun SettingsScreenHolidayLargeTextPreview() {
  SettingsScreenOf(PreviewSettings(holiday = true))
}
