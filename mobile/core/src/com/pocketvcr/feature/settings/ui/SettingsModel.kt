package com.pocketvcr.feature.settings.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.analytics.Analytics
import com.pocketvcr.core.domain.analytics.AnalyticsEvent
import com.pocketvcr.core.domain.analytics.CountBucket
import com.pocketvcr.core.domain.analytics.SettingKey
import com.pocketvcr.core.domain.analytics.UsageCounts
import com.pocketvcr.core.domain.analytics.token
import com.pocketvcr.core.domain.app.AppVersion
import com.pocketvcr.core.domain.appicon.AppIcon
import com.pocketvcr.core.domain.crash.CrashReports
import com.pocketvcr.core.domain.export.ExportSession
import com.pocketvcr.core.domain.export.ExportState
import com.pocketvcr.core.domain.library.LibraryAccess
import com.pocketvcr.core.domain.library.LibraryGrant
import com.pocketvcr.core.domain.look.TapeSpeed
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.membership.RestoreFlow
import com.pocketvcr.core.domain.membership.RestoreState
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.settings.AppSettings
import com.pocketvcr.core.domain.settings.SettingsRepository
import com.pocketvcr.core.domain.store.AppUserId
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.platform.app.AppInfo
import com.pocketvcr.core.platform.app.StoreListing
import com.pocketvcr.core.platform.appicon.AppIconSwitcher
import com.pocketvcr.core.platform.haptics.Haptics
import com.pocketvcr.core.platform.sound.SoundEffects
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Log = Logger.withTag("Settings")

/** Shows the stored settings and stores each change as it is made (screens.md section 10). */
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
  private val restoreFlow: RestoreFlow,
  private val crashReports: CrashReports,
  private val usageCounts: UsageCounts,
  private val analytics: Analytics,
) : UiStateViewModel<SettingsModel.State, SettingsModel.Event>(
    State(
      repository.settings.value,
      vibrationAvailable = haptics.available,
      soundAvailable = sounds.available,
      chooseVideosShown = library.access() == LibraryAccess.Limited,
      version = appInfo.version,
      internalAvailable = appInfo.isDebugBuild,
      store = StoreRowState(membership.standing.value).takeIf { membership.storeOpen },
      storeListing = appInfo.storeListing,
      supportId = membership.appUserId,
      crashReports = crashReports.on.value.takeIf { crashReports.available },
      usageCounts = usageCounts.on.value.takeIf { usageCounts.available },
    ),
  ) {
  private var wearWrite: Job? = null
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
    restoreFlow.state.mergeState { state, restore -> state.copy(store = state.store?.copy(restore = restore)) }
    if (crashReports.available) crashReports.on.mergeState { state, on -> state.copy(crashReports = on) }
    if (usageCounts.available) usageCounts.on.mergeState { state, on -> state.copy(usageCounts = on) }
  }

  /** The store is asked only here, when the customer asks. */
  fun restore() {
    viewModelScope.launch { if (restoreFlow.restore()) emit(Event.Restored) }
  }

  fun dismissRestoreNotice() = restoreFlow.dismiss()

  fun refreshAccess() = updateState { it.copy(chooseVideosShown = library.access() == LibraryAccess.Limited) }

  /** The system holds the icon and the picker changes it, so it is read again whenever the screen comes back. */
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
    // UNDISPATCHED and NonCancellable: leaving the screen right after confirming must not stop the sweep.
    viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
      withContext(NonCancellable) {
        analytics.track(AnalyticsEvent.ShelfCleared(CountBucket.of(tapes.tapes.first().size)))
        tapes.clear()
      }
    }
  }

  fun setAutoPlay(on: Boolean) = store(SettingKey.AutoPlay, token(on)) { it.copy(autoPlay = on) }

  fun setAutoRewind(on: Boolean) = store(SettingKey.AutoRewind, token(on)) { it.copy(autoRewind = on) }

  fun setTapeSpeed(speed: TapeSpeed) = store(SettingKey.DefaultSpeed, token(speed.name)) { it.copy(tapeSpeed = speed) }

  fun setTvGlass(on: Boolean) = store(SettingKey.TvGlass, token(on)) { it.copy(tvGlass = on) }

  fun setDeckSounds(on: Boolean) = store(SettingKey.Sounds, token(on)) { it.copy(deckSounds = on) }

  fun setVibration(on: Boolean) = store(SettingKey.Vibration, token(on)) { it.copy(vibration = on) }

  /** Kept apart from the other settings, and starts or stops the reports at once. */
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

  /** What Settings opened or copied, counted by which it was and nothing more. */
  fun count(event: AnalyticsEvent) = analytics.track(event)

  /**
   * A drag sends a value on every frame, so the wear is shown at once and stored one write at a
   * time, each write taking the value shown when it starts. Once it has been moved here, the
   * stored wear no longer replaces the one shown: it only ever trails it.
   */
  fun setWear(wear: Float) {
    wearChanged = true
    updateState { it.copy(settings = it.settings.copy(wear = wear.coerceIn(0f, 1f))) }
    if (wearWrite?.isActive == true) return
    wearWrite =
      viewModelScope.launch {
        // A drag that ends as the screen is left would otherwise lose its last value.
        withContext(NonCancellable) {
          do {
            val shown = state.value.settings.wear
            repository.update { it.copy(wear = shown) }
          } while (state.value.settings.wear != shown)
          // Once a drag, as a quarter of the dial: never the value itself.
          analytics.track(AnalyticsEvent.SettingChanged(SettingKey.DefaultWear, wearBucket(state.value.settings.wear)))
        }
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
    /** True in a development build, where the version row opens the internal settings. */
    val internalAvailable: Boolean = false,
    /** Null where the icon cannot change, and until the system has said which one is showing. */
    val appIcon: AppIcon? = null,
    /** Null where nothing is sold, which hides the store's group. */
    val store: StoreRowState? = null,
    /** Null where the app does not ship through a store, which hides "Rate the app". */
    val storeListing: StoreListing? = null,
    /** The RevenueCat app user ID. Null where there is none, which hides the row and leaves it out of a deletion request. */
    val supportId: AppUserId? = null,
    /** The Crash reports switch, null where nothing is sent (desktop and web). */
    val crashReports: Boolean? = null,
    /** The Usage counts switch, null where nothing is counted (desktop and web). */
    val usageCounts: Boolean? = null,
  )

  @Immutable
  internal data class StoreRowState(
    val standing: Standing,
    val restore: RestoreState = RestoreState(),
  )

  internal sealed interface Event {
    data object Restored : Event
  }
}

private const val WearQuarters = 4

/** The wear as the quarter of the dial it is in, `q1` for the freshest to `q4`. */
internal fun wearBucket(wear: Float): String =
  "q" + ((wear.coerceIn(0f, 1f) * WearQuarters).toInt() + 1).coerceAtMost(WearQuarters)
