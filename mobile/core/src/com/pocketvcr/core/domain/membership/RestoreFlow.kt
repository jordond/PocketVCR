package com.pocketvcr.core.domain.membership

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.analytics.Analytics
import com.pocketvcr.core.domain.analytics.AnalyticsEvent
import com.pocketvcr.core.domain.analytics.RestoreKind
import com.pocketvcr.core.domain.analytics.counted
import com.pocketvcr.core.domain.store.BillingFailure
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** A restore that brought nothing back, which is said in a dialog. */
@Immutable
sealed interface RestoreNotice {
  data object NothingToRestore : RestoreNotice

  data class Failed(
    val failure: BillingFailure,
  ) : RestoreNotice
}

@Immutable
data class RestoreState(
  val restoring: Boolean = false,
  val notice: RestoreNotice? = null,
)

/**
 * A restore as the store and Settings both show it: a button that is busy, then a snackbar or a
 * dialog. Each screen has its own.
 */
@Inject
class RestoreFlow(
  private val repository: MembershipRepository,
  private val analytics: Analytics,
) {
  private val current = MutableStateFlow(RestoreState())

  val state: StateFlow<RestoreState> = current.asStateFlow()

  /** True when the purchases came back, which the caller says with a snackbar. */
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
