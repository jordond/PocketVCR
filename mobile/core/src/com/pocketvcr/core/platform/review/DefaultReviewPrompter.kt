package com.pocketvcr.core.platform.review

import co.touchlab.kermit.Logger
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.analytics.Analytics
import com.pocketvcr.core.domain.analytics.AnalyticsEvent
import com.pocketvcr.core.domain.review.ReviewPolicy
import com.pocketvcr.core.domain.review.ReviewPrompter
import com.pocketvcr.core.domain.review.ReviewState
import com.pocketvcr.core.domain.review.shouldAskForReview
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.platform.store.StoreFactory
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock

internal const val ReviewStoreName = "review"

private val Log = Logger.withTag("ReviewPrompter")

/**
 * Counts kept copies and makes a prompt ready when [shouldAskForReview] passes; leaving the export
 * screen asks for it. The prompt is spent when it is asked for, not when it is made ready, so one
 * lost to the app being closed first is not wasted.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultReviewPrompter(
  stores: StoreFactory,
  private val clock: Clock,
  private val analytics: Analytics,
  private val scope: CoroutineScope,
) : ReviewPrompter {
  private val store = stores.create(ReviewStoreName, ReviewState.serializer(), ReviewState())
  private val lock = Mutex()
  private val asks = Channel<Unit>(Channel.CONFLATED)
  private var ready = false
  private var askedThisSession = false
  private var automation = false

  override val requests: Flow<Unit> = asks.receiveAsFlow()

  override fun onCopySaved() {
    locked { count() }
  }

  override fun onExportClosed() {
    scope.launch(start = CoroutineStart.UNDISPATCHED) {
      val ask =
        lock.withLock {
          ready.also {
            ready = false
            if (it) askedThisSession = true
          }
        }
      if (!ask) return@launch
      delay(ReviewPolicy.AfterCloseDelay)
      val now = clock.now()
      nullOnFailure(Log, "Spending the review prompt failed") {
        store.update { it.copy(promptCount = it.promptCount + 1, lastPromptAt = now) }
      } ?: return@launch
      analytics.track(AnalyticsEvent.ReviewPromptRequested)
      asks.trySend(Unit)
    }
  }

  override fun holdOffThisSession() {
    locked {
      ready = false
      askedThisSession = true
    }
  }

  override fun setAutomation(on: Boolean) {
    locked {
      automation = on
      if (on) ready = false
    }
  }

  private suspend fun count() {
    val now = clock.now()
    val counted =
      nullOnFailure(Log, "Counting a save toward the review prompt failed") {
        store.update { it.copy(saves = it.saves + 1, firstSaveAt = it.firstSaveAt ?: now) }
      } ?: return
    if (!automation && shouldAskForReview(counted, now, askedThisSession)) ready = true
  }

  // Undispatched, so the lock is taken before this returns: a close that follows waits for the
  // count and cannot miss the prompt it makes ready.
  private fun locked(block: suspend () -> Unit) {
    scope.launch(start = CoroutineStart.UNDISPATCHED) { lock.withLock { block() } }
  }
}
