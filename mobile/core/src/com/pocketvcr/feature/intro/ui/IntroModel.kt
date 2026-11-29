package com.pocketvcr.feature.intro.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.data.analytics.Analytics
import com.pocketvcr.core.data.analytics.UsageCounts
import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.EmptyCoroutineContext

/**
 * Writes on the application scope: the screen is closed straight after it is left.
 */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class IntroModel(
  private val repository: SettingsRepository,
  private val usageCounts: UsageCounts,
  private val analytics: Analytics,
  private val appScope: CoroutineScope,
) : UiStateViewModel<IntroModel.State, IntroModel.Event>(
    State(usageCounts = usageCounts.on.value.takeIf { usageCounts.available }),
  ) {
  // Seen before this showing: it was opened again from Settings.
  private val replay = repository.settings.value.introSeen
  private var leaving = false

  // The Model's own dispatcher, for work on the application scope, which outlives the screen. It keeps the
  // order the work was asked in and the one thread the state is read on.
  private val onModelThread = viewModelScope.coroutineContext[ContinuationInterceptor] ?: EmptyCoroutineContext

  init {
    if (usageCounts.available) usageCounts.on.mergeState { state, on -> state.copy(usageCounts = on) }
  }

  /**
   * Nothing is written or sent until the last card, which carries the usage counts notice, is in front.
   */
  fun noticeSeen() {
    if (!usageCounts.available || usageCounts.noticeShown.value) return
    appScope.launch(onModelThread) { usageCounts.markNoticeShown() }
  }

  fun setUsageCounts(on: Boolean) {
    appScope.launch(onModelThread) { usageCounts.setOn(on) }
  }

  fun finish(card: Int) = leave(completed = true, lastCard = card)

  fun skip(card: Int) = leave(completed = false, lastCard = card)

  private fun leave(
    completed: Boolean,
    lastCard: Int,
  ) {
    if (leaving) return
    leaving = true
    analytics.track(AnalyticsEvent.IntroFinished(completed = completed, lastCard = lastCard, replay = replay))
    appScope.launch(onModelThread) { repository.update { it.copy(introSeen = true) } }
    emit(Event.Leave)
  }

  @Immutable
  internal data class State(
    /**
     * Null where nothing is counted, which leaves the notice out.
     */
    val usageCounts: Boolean?,
  )

  internal sealed interface Event {
    data object Leave : Event
  }
}
