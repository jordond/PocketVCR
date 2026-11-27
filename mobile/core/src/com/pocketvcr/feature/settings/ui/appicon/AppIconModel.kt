package com.pocketvcr.feature.settings.ui.appicon

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.analytics.Analytics
import com.pocketvcr.core.domain.analytics.AnalyticsEvent
import com.pocketvcr.core.domain.analytics.token
import com.pocketvcr.core.domain.appicon.AppIcon
import com.pocketvcr.core.domain.export.ExportSession
import com.pocketvcr.core.domain.export.ExportState
import com.pocketvcr.core.domain.membership.Gate
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.allows
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.platform.appicon.AppIconSwitcher
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.launch

private val Log = Logger.withTag("AppIcon")

/**
 * Picks the home-screen icon (screens.md section 10a). The system holds the icon, so
 * [State.current] is only ever read back from [switcher], when the screen opens and after each
 * switch. A tap only selects, and nothing switches until [apply].
 */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class AppIconModel(
  private val switcher: AppIconSwitcher,
  exports: ExportSession,
  membership: MembershipRepository,
  private val analytics: Analytics,
) : UiStateViewModel<AppIconModel.State, AppIconModel.Event>(
    State(mayDropHomeShortcut = switcher.mayDropHomeShortcut, standing = membership.standing.value),
  ) {
  init {
    membership.standing.mergeState { state, standing -> state.copy(standing = standing) }
    exports.state.mergeState { state, export -> state.copy(exportRunning = export is ExportState.Running) }
    viewModelScope.launch { readCurrent() }
  }

  fun select(icon: AppIcon) =
    updateState { if (it.busy) it else it.copy(selected = icon.takeIf { picked -> picked != it.current }) }

  /** A failed read of [AppIconSwitcher.closesApp] warns anyway: a close that was not announced reads as a crash. */
  fun apply() {
    val icon = state.value.takeIf { it.applyEnabled && !it.busy }?.selected ?: return
    analytics.track(AnalyticsEvent.AppIconChanged(token(icon.name), owned = icon !in state.value.locked))
    if (icon in state.value.locked) {
      emit(Event.OpenGate(Gate.Icons))
      return
    }
    updateState { it.copy(busy = true) }
    viewModelScope.launch {
      val closesApp =
        nullOnFailure(Log, "Asking whether the switch closes the app threw") { switcher.closesApp(icon) } ?: true
      if (closesApp) {
        updateState { it.copy(busy = false, warning = icon) }
      } else {
        switchTo(icon)
      }
    }
  }

  fun confirmApply() {
    val snapshot = state.value
    val icon = snapshot.warning ?: return
    updateState { it.copy(warning = null) }
    if (snapshot.exportRunning || snapshot.busy || icon in snapshot.locked) return
    updateState { it.copy(busy = true) }
    viewModelScope.launch { switchTo(icon) }
  }

  fun dismissWarning() = updateState { it.copy(warning = null) }

  private suspend fun switchTo(icon: AppIcon) {
    val switched = nullOnFailure(Log, "Switching the app icon to ${icon.id} threw") { switcher.set(icon) } ?: false
    readCurrent()
    updateState { it.copy(busy = false, selected = if (switched) null else it.selected) }
    if (!switched) emit(Event.Failed)
  }

  private suspend fun readCurrent() {
    val current = nullOnFailure(Log, "Reading the app icon threw") { switcher.current() } ?: return
    updateState { it.copy(current = current, selected = it.selected.takeIf { picked -> picked != current }) }
  }

  @Immutable
  internal data class State(
    /** Null until the system has answered, so no tile says "In use" before it is known. */
    val current: AppIcon? = null,
    /** Picked and not yet applied. [current] stays what the system shows. */
    val selected: AppIcon? = null,
    val busy: Boolean = false,
    val exportRunning: Boolean = false,
    /** The icon whose switch waits for the user to accept that the app closes. */
    val warning: AppIcon? = null,
    val mayDropHomeShortcut: Boolean = false,
    val standing: Standing = Standing(),
  ) {
    val checked: AppIcon? = selected ?: current
    val applyShown: Boolean = selected != null

    /** The icons that are the card's. A guest can pick one to look at it, and not use it. */
    val locked: Set<AppIcon> = AppIcon.entries.filterNotTo(mutableSetOf(), standing::allows)

    /** The picked icon is the card's, so the button leads to the card and switches nothing. */
    val selectedLocked: Boolean = selected in locked

    /** Closing the app would lose a running export, as clearing the shelf would. */
    val applyEnabled: Boolean = applyShown && (selectedLocked || !exportRunning)
  }

  internal sealed interface Event {
    data object Failed : Event

    data class OpenGate(
      val gate: Gate,
    ) : Event
  }
}
