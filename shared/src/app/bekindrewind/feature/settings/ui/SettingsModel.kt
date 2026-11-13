package app.bekindrewind.feature.settings.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.domain.export.ExportSession
import app.bekindrewind.core.domain.export.ExportState
import app.bekindrewind.core.domain.library.LibraryAccess
import app.bekindrewind.core.domain.look.TapeSpeed
import app.bekindrewind.core.domain.settings.AppSettings
import app.bekindrewind.core.domain.settings.SettingsRepository
import app.bekindrewind.core.domain.tape.TapeRepository
import app.bekindrewind.core.platform.app.AppInfo
import app.bekindrewind.core.platform.app.AppVersion
import app.bekindrewind.core.platform.files.VideoLibrary
import app.bekindrewind.core.platform.haptics.Haptics
import app.bekindrewind.core.platform.sound.SoundEffects
import dev.stateholder.extensions.viewmodel.StateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Shows the stored settings and stores each change as it is made (screens.md section 10). */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class SettingsModel(
  private val repository: SettingsRepository,
  haptics: Haptics,
  sounds: SoundEffects,
  private val library: VideoLibrary,
  private val tapes: TapeRepository,
  exports: ExportSession,
  appInfo: AppInfo,
) : StateViewModel<SettingsModel.State>(
    State(
      repository.settings.value,
      vibrationAvailable = haptics.available,
      soundAvailable = sounds.available,
      chooseVideosShown = library.access() == LibraryAccess.Limited,
      version = appInfo.version,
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
  }

  fun refreshAccess() = updateState { it.copy(chooseVideosShown = library.access() == LibraryAccess.Limited) }

  fun askToClearShelf() = updateState { if (it.exportRunning) it else it.copy(confirmingClear = true) }

  fun keepShelf() = updateState { it.copy(confirmingClear = false) }

  fun clearShelf() {
    val exportStartedMeanwhile = state.value.exportRunning
    updateState { it.copy(confirmingClear = false) }
    if (exportStartedMeanwhile) return
    // ATOMIC and NonCancellable: leaving the screen right after confirming must not stop the sweep.
    viewModelScope.launch(start = CoroutineStart.ATOMIC) { withContext(NonCancellable) { tapes.clear() } }
  }

  fun setAutoPlay(on: Boolean) = store { it.copy(autoPlay = on) }

  fun setAutoRewind(on: Boolean) = store { it.copy(autoRewind = on) }

  fun setTapeSpeed(speed: TapeSpeed) = store { it.copy(tapeSpeed = speed) }

  fun setTvGlass(on: Boolean) = store { it.copy(tvGlass = on) }

  fun setDeckSounds(on: Boolean) = store { it.copy(deckSounds = on) }

  fun setVibration(on: Boolean) = store { it.copy(vibration = on) }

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
        }
      }
  }

  private fun store(change: (AppSettings) -> AppSettings) {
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
  )
}
