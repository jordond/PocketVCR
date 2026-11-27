package com.pocketvcr.feature.intro.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.analytics.Analytics
import com.pocketvcr.core.domain.analytics.AnalyticsEvent
import com.pocketvcr.core.domain.analytics.UsageCounts
import com.pocketvcr.core.domain.settings.SettingsRepository
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class IntroModel(
  private val repository: SettingsRepository,
  private val usageCounts: UsageCounts,
  private val analytics: Analytics,
) : ViewModel() {
  /** Seen before this showing: it was opened again from Settings. */
  private val replay = repository.settings.value.introSeen

  /** Whether the last card carries the notice of the usage counts and their switch: where anything is counted. */
  val noticeShown: Boolean get() = usageCounts.available

  /** The Usage counts switch, as the last card shows it. */
  val usageCountsOn: StateFlow<Boolean> get() = usageCounts.on

  /** The last card, which carries the notice, is in front. Until then nothing is written or sent. */
  fun noticeSeen() {
    if (!usageCounts.available || usageCounts.noticeShown.value) return
    viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
      withContext(NonCancellable) { usageCounts.markNoticeShown() }
    }
  }

  fun setUsageCounts(on: Boolean) {
    viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) { withContext(NonCancellable) { usageCounts.setOn(on) } }
  }

  /** [completed] by the last card's button, or skipped from [lastCard]. */
  fun markSeen(
    completed: Boolean,
    lastCard: Int,
  ) {
    analytics.track(AnalyticsEvent.IntroFinished(completed = completed, lastCard = lastCard, replay = replay))
    // The screen is closed straight after, which clears this scope; UNDISPATCHED starts the write even then.
    viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
      withContext(NonCancellable) { repository.update { it.copy(introSeen = true) } }
    }
  }
}
