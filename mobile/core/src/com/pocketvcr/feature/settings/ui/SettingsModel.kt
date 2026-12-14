package com.pocketvcr.feature.settings.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.analytics.Analytics
import com.pocketvcr.core.data.analytics.UsageCounts
import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.data.settings.CrashReportsRepository
import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.export.ExportSession
import com.pocketvcr.core.domain.holiday.HolidayTheme
import com.pocketvcr.core.domain.library.LibraryGrant
import com.pocketvcr.core.domain.membership.RestoreController
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.CountBucket
import com.pocketvcr.core.model.analytics.LegalPage
import com.pocketvcr.core.model.analytics.SettingKey
import com.pocketvcr.core.model.analytics.StoreDoor
import com.pocketvcr.core.model.analytics.token
import com.pocketvcr.core.model.app.AppVersion
import com.pocketvcr.core.model.appicon.AppIcon
import com.pocketvcr.core.model.export.ExportState
import com.pocketvcr.core.model.library.LibraryAccess
import com.pocketvcr.core.model.look.TapeSpeed
import com.pocketvcr.core.model.membership.RestoreState
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.settings.AppSettings
import com.pocketvcr.core.model.store.AppUserId
import com.pocketvcr.core.platform.app.AppInfo
import com.pocketvcr.core.platform.app.AppListing
import com.pocketvcr.core.platform.app.ExternalLink
import com.pocketvcr.core.platform.appicon.AppIconSwitcher
import com.pocketvcr.core.platform.haptics.Haptics
import com.pocketvcr.core.platform.sound.SoundEffects
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.EmptyCoroutineContext

private val Log = Logger.withTag("Settings")

@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class SettingsModel(
  private val repository: SettingsRepository,
  haptics: Haptics,
  sounds: SoundEffects,
  private val library: LibraryGrant,
  private val tapes: TapeRepository,
  exports: ExportSession,
  appInfo: AppInfo,
  private val appIcons: AppIconSwitcher,
  membership: MembershipRepository,
  private val restoreController: RestoreController,
  private val crashReports: CrashReportsRepository,
  private val usageCounts: UsageCounts,
  private val analytics: Analytics,
  private val appScope: CoroutineScope,
  private val holidayTheme: HolidayTheme,
) : UiStateViewModel<SettingsModel.State, SettingsModel.Event>(
    State(
      repository.settings.value,
      vibrationAvailable = haptics.available,
      soundAvailable = sounds.available,
      chooseVideosShown = library.access() == LibraryAccess.Limited,
      version = appInfo.version,
      internalAvailable = appInfo.isDebugBuild,
      store = StoreRowState(membership.standing.value).takeIf { membership.storeOpen },
      appListing = appInfo.appListing,
      supportId = membership.appUserId,
      crashReports = crashReports.on.value.takeIf { crashReports.available },
      usageCounts = usageCounts.on.value.takeIf { usageCounts.available },
      holiday = holidayRow(holidayTheme.season.value, holidayTheme.shown.value),
    ),
  ) {
  private var wearWrite: Job? = null

  // The Model's own dispatcher, for work on the application scope, which outlives the screen. It keeps the
  // order the work was asked in and the one thread the state is read on.
  private val onModelThread = viewModelScope.coroutineContext[ContinuationInterceptor] ?: EmptyCoroutineContext
  private var wearChanged = false

  init {
    repository.settings.mergeState { state, stored ->
      state.copy(settings = if (wearChanged) stored.copy(wear = state.settings.wear) else stored)
    }
    tapes.tapes.mergeState { state, shelf -> state.copy(shelfHasTapes = shelf.isNotEmpty()) }
    exports.state.mergeState { state, export -> state.copy(exportRunning = export is ExportState.Running) }
    refreshAppIcon()
    membership.standing.mergeState { state, standing ->
      state.copy(store = state.store?.copy(standing = standing))
    }
    restoreController.state.mergeState { state, restore -> state.copy(store = state.store?.copy(restore = restore)) }
    if (crashReports.available) crashReports.on.mergeState { state, on -> state.copy(crashReports = on) }
    if (usageCounts.available) usageCounts.on.mergeState { state, on -> state.copy(usageCounts = on) }
    combine(holidayTheme.season, holidayTheme.shown, ::holidayRow).mergeState { state, row ->
      state.copy(holiday = row)
    }
  }

  /**
   * The store is asked only here, when the customer asks.
   */
  fun restore() {
    viewModelScope.launch { if (restoreController.restore()) emit(Event.Restored) }
  }

  fun dismissRestoreNotice() = restoreController.dismiss()

  fun refreshAccess() = updateState { it.copy(chooseVideosShown = library.access() == LibraryAccess.Limited) }

  /**
   * The system holds the icon and the picker changes it, so it is read again whenever the screen comes back.
   */
  fun refreshAppIcon() {
    if (!appIcons.isSupported) return
    viewModelScope.launch {
      val icon = nullOnFailure(Log, "Reading the app icon threw") { appIcons.current() } ?: return@launch
      updateState { it.copy(appIcon = icon) }
    }
  }

  fun askToClearShelf() = updateState { if (it.exportRunning) it else it.copy(confirmingClear = true) }

  fun keepShelf() = updateState { it.copy(confirmingClear = false) }

  fun clearShelf() {
    val exportStartedMeanwhile = state.value.exportRunning
    updateState { it.copy(confirmingClear = false) }
    if (exportStartedMeanwhile) return
    // Leaving the screen right after confirming must not stop the sweep.
    appScope.launch(onModelThread) {
      analytics.track(AnalyticsEvent.ShelfCleared(CountBucket.of(tapes.tapes.first().size)))
      tapes.clear()
    }
  }

  fun setAutoPlay(on: Boolean) = store(SettingKey.AutoPlay, token(on)) { it.copy(autoPlay = on) }

  fun setAutoRewind(on: Boolean) = store(SettingKey.AutoRewind, token(on)) { it.copy(autoRewind = on) }

  fun setTapeSpeed(speed: TapeSpeed) = store(SettingKey.DefaultSpeed, token(speed.name)) { it.copy(tapeSpeed = speed) }

  fun setTvGlass(on: Boolean) = store(SettingKey.TvGlass, token(on)) { it.copy(tvGlass = on) }

  fun setDeckSounds(on: Boolean) = store(SettingKey.Sounds, token(on)) { it.copy(deckSounds = on) }

  fun setVibration(on: Boolean) = store(SettingKey.Vibration, token(on)) { it.copy(vibration = on) }

  /**
   * Turns the holiday theme on or off. Off holds for this season only.
   */
  fun setHolidayTheme(on: Boolean) {
    viewModelScope.launch { holidayTheme.setOn(on) }
  }

  /**
   * Kept apart from the other settings, and starts or stops the reports at once.
   */
  fun setCrashReports(on: Boolean) {
    crashReports.setOn(on)
    analytics.track(AnalyticsEvent.CrashReportsChanged(on))
  }

  /**
   * Off stops the counts, drops what is queued, asks the server to erase what it holds and deletes
   * the analytics ID. No event says so: off means nothing further is sent.
   */
  fun setUsageCounts(on: Boolean) {
    viewModelScope.launch { usageCounts.setOn(on) }
  }

  fun showIntro() {
    analytics.track(AnalyticsEvent.IntroReplayed)
    emit(Event.ShowIntro)
  }

  fun showLicences() {
    analytics.track(AnalyticsEvent.LicencesOpened)
    emit(Event.ShowLicences)
  }

  fun openStore() {
    analytics.track(AnalyticsEvent.StoreOpened(StoreDoor.Settings))
    emit(Event.OpenStore)
  }

  fun openPrivacyPolicy() {
    analytics.track(AnalyticsEvent.LegalOpened(LegalPage.Privacy))
    emit(Event.Open(PrivacyPolicyLink))
  }

  fun openTerms() {
    analytics.track(AnalyticsEvent.LegalOpened(LegalPage.Terms))
    emit(Event.Open(TermsLink))
  }

  fun openSourceCode() {
    emit(Event.Open(SourceCodeLink))
  }

  fun rateApp() {
    analytics.track(AnalyticsEvent.RateAppTapped)
    state.value.appListing?.let { emit(Event.Rate(it)) }
  }

  fun copySupportId() {
    analytics.track(AnalyticsEvent.SupportIdCopied)
    state.value.supportId?.let { emit(Event.CopySupportId(it)) }
  }

  fun requestDataDeletion() {
    analytics.track(AnalyticsEvent.DeletionRequestStarted)
    emit(Event.RequestDataDeletion(state.value.supportId))
  }

  /**
   * Shows the wear at once and stores it one write at a time, since a drag sends a value on every frame.
   * Each write takes the value shown when it starts. Once moved here, the stored wear no longer replaces
   * the one shown: it only ever trails it.
   */
  fun setWear(wear: Float) {
    wearChanged = true
    updateState { it.copy(settings = it.settings.copy(wear = wear.coerceIn(0f, 1f))) }
    if (wearWrite?.isActive == true) return
    // A drag that ends as the screen is left would otherwise lose its last value.
    wearWrite =
      appScope.launch(onModelThread) {
        do {
          val shown = state.value.settings.wear
          repository.update { it.copy(wear = shown) }
        } while (state.value.settings.wear != shown)
        // Once a drag, as a quarter of the dial: never the value itself.
        analytics.track(AnalyticsEvent.SettingChanged(SettingKey.DefaultWear, wearBucket(state.value.settings.wear)))
      }
  }

  private fun store(
    key: SettingKey,
    value: String,
    change: (AppSettings) -> AppSettings,
  ) {
    analytics.track(AnalyticsEvent.SettingChanged(key, value))
    viewModelScope.launch { repository.update(change) }
  }

  @Immutable
  internal data class State(
    val settings: AppSettings,
    val vibrationAvailable: Boolean,
    val soundAvailable: Boolean,
    val chooseVideosShown: Boolean = false,
    val shelfHasTapes: Boolean = false,
    val exportRunning: Boolean = false,
    val confirmingClear: Boolean = false,
    val version: AppVersion? = null,
    /**
     * Set in a development build, where the version row opens the internal settings.
     */
    val internalAvailable: Boolean = false,
    /**
     * Null where the icon cannot change, and until the system has said which one is showing.
     */
    val appIcon: AppIcon? = null,
    /**
     * Null where nothing is sold, which hides the store's group.
     */
    val store: StoreRowState? = null,
    /**
     * Null where the app does not ship through a store, which hides "Rate the app".
     */
    val appListing: AppListing? = null,
    /**
     * Null where there is none, which hides the row and leaves it out of a deletion request.
     */
    val supportId: AppUserId? = null,
    /**
     * Null where nothing is sent (desktop and web).
     */
    val crashReports: Boolean? = null,
    /**
     * Null where nothing is counted (desktop and web).
     */
    val usageCounts: Boolean? = null,
    /**
     * Null out of season, which hides the Holidays group.
     */
    val holiday: HolidayRow? = null,
  )

  @Immutable
  internal data class HolidayRow(
    val on: Boolean,
  )

  @Immutable
  internal data class StoreRowState(
    val standing: Standing,
    val restore: RestoreState = RestoreState(),
  )

  internal sealed interface Event {
    data object Restored : Event

    data object ShowIntro : Event

    data object ShowLicences : Event

    data object OpenStore : Event

    data class Open(
      val link: ExternalLink,
    ) : Event

    data class Rate(
      val listing: AppListing,
    ) : Event

    data class CopySupportId(
      val id: AppUserId,
    ) : Event

    data class RequestDataDeletion(
      val id: AppUserId?,
    ) : Event
  }
}

private const val WearQuarters = 4

private fun holidayRow(
  season: Int?,
  shown: Boolean,
): SettingsModel.HolidayRow? = season?.let { SettingsModel.HolidayRow(on = shown) }

/**
 * `q1` for the freshest quarter to `q4`.
 */
internal fun wearBucket(wear: Float): String =
  "q" + ((wear.coerceIn(0f, 1f) * WearQuarters).toInt() + 1).coerceAtMost(WearQuarters)
