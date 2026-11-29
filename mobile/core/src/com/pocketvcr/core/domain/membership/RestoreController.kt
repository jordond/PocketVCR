package com.pocketvcr.core.domain.membership

import com.pocketvcr.core.data.analytics.Analytics
import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.RestoreKind
import com.pocketvcr.core.model.analytics.counted
import com.pocketvcr.core.model.membership.RestoreNotice
import com.pocketvcr.core.model.membership.RestoreOutcome
import com.pocketvcr.core.model.membership.RestoreState
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Runs a restore as the store and Settings both show it: a busy button, then a snackbar or a dialog. Each screen has
 * its own.
 */
@Inject
internal class RestoreController(
  private val repository: MembershipRepository,
  private val analytics: Analytics,
) {
  private val current = MutableStateFlow(RestoreState())

  val state: StateFlow<RestoreState> = current.asStateFlow()

  /**
   * True when the purchases came back, which the caller says with a snackbar.
   */
  suspend fun restore(): Boolean {
    if (current.value.restoring) return false
    current.value = RestoreState(restoring = true)
    val notice =
      try {
        when (val outcome = repository.restore()) {
          is RestoreOutcome.Restored -> {
            analytics.track(AnalyticsEvent.RestoreFinished(RestoreKind.Restored))
            null
          }
          RestoreOutcome.NothingToRestore -> {
            analytics.track(AnalyticsEvent.RestoreFinished(RestoreKind.Nothing))
            RestoreNotice.NothingToRestore
          }
          is RestoreOutcome.Failed -> {
            analytics.track(AnalyticsEvent.RestoreFinished(RestoreKind.Failed, outcome.failure.counted))
            RestoreNotice.Failed(outcome.failure)
          }
        }
      } finally {
        current.update { it.copy(restoring = false) }
      }
    current.value = RestoreState(notice = notice)
    return notice == null
  }

  fun dismiss() = current.update { it.copy(notice = null) }
}
