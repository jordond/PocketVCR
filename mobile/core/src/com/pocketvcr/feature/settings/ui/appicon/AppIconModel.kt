package com.pocketvcr.feature.settings.ui.appicon

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.analytics.Analytics
import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.export.ExportSession
import com.pocketvcr.core.domain.membership.GateRequests
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.token
import com.pocketvcr.core.model.appicon.AppIcon
import com.pocketvcr.core.model.export.ExportState
import com.pocketvcr.core.model.membership.Gate
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.membership.allows
import com.pocketvcr.core.platform.appicon.AppIconSwitcher
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.launch

private val Log = Logger.withTag("AppIcon")

/**
 * The system holds the icon, so [State.current] is only read back from [switcher]. Nothing switches until [apply].
 */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class AppIconModel(
  private val switcher: AppIconSwitcher,
  exports: ExportSession,
  membership: MembershipRepository,
  private val analytics: Analytics,
  private val gates: GateRequests,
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

  /**
   * A failed read of [AppIconSwitcher.closesApp] warns anyway: a close that was not announced reads as a crash.
   */
  fun apply() {
    val icon = state.value.takeIf { it.applyEnabled && !it.busy }?.selected ?: return
    analytics.track(AnalyticsEvent.AppIconChanged(token(icon.name), owned = icon !in state.value.locked))
    if (icon in state.value.locked) {
      gates.request(Gate.Icons)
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
    /**
     * Null until the system has answered, so no tile says "In use" before it is known.
     */
    val current: AppIcon? = null,
    val selected: AppIcon? = null,
    val busy: Boolean = false,
    val exportRunning: Boolean = false,
    val warning: AppIcon? = null,
    val mayDropHomeShortcut: Boolean = false,
    val standing: Standing = Standing(),
  ) {
    val checked: AppIcon? = selected ?: current
    val applyShown: Boolean = selected != null

    /**
     * A guest can pick one of the card's icons to look at it, and not use it.
     */
    val locked: Set<AppIcon> = AppIcon.entries.filterNotTo(mutableSetOf(), standing::allows)

    val selectedLocked: Boolean = selected in locked

    /**
     * Closing the app would lose a running export, as clearing the shelf would.
     */
    val applyEnabled: Boolean = applyShown && (selectedLocked || !exportRunning)
  }

  internal sealed interface Event {
    data object Failed : Event
  }
}
