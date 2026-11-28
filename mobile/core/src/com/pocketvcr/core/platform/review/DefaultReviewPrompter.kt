package com.pocketvcr.core.platform.review

import co.touchlab.kermit.Logger
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.analytics.Analytics
import com.pocketvcr.core.domain.analytics.AnalyticsEvent
import com.pocketvcr.core.domain.export.ExportSession
import com.pocketvcr.core.domain.export.ExportState
import com.pocketvcr.core.domain.membership.MembershipRepository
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
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock

internal const val ReviewStoreName = "review"

private val Log = Logger.withTag("ReviewPrompter")

/**
 * Counts kept copies and makes a prompt ready when [shouldAskForReview] passes; leaving the export
 * screen requests it. The prompt is spent when the store was asked ([onAsked]), not when it is made
 * ready or requested, so one lost to the app being closed or sent to the background is not wasted.
 * A purchase anywhere in the app or a failed export holds it off until the next launch.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultReviewPrompter(
  stores: StoreFactory,
  private val clock: Clock,
  private val analytics: Analytics,
  membership: MembershipRepository,
  session: ExportSession,
  private val scope: CoroutineScope,
) : ReviewPrompter {
  private val store = stores.create(ReviewStoreName, ReviewState.serializer(), ReviewState())
  private val lock = Mutex()

  // No replay and no buffer kept for a missing collector: a request made while the app is in the
  // background is dropped, not shown later over whatever screen is open then.
  private val asks = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
  private var ready = false
  private var askedThisSession = false
  private var heldOff = false
  private var requested = false
  private var automation = false

  override val requests: Flow<Unit> = asks.asSharedFlow()

  init {
    // The first standing is the one the app opened with, not a change.
    scope.launch { membership.standing.drop(1).collect { holdOff() } }
    scope.launch { session.state.filterIsInstance<ExportState.Failed>().collect { holdOff() } }
  }

  override fun onCopySaved(onScreen: Boolean) {
    locked { count(onScreen) }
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
      val go =
        lock.withLock {
          if (!heldOff) requested = true
          !heldOff
        }
      if (go) asks.tryEmit(Unit)
    }
  }

  override fun onAsked() {
    locked {
      if (!requested) return@locked
      requested = false
      analytics.track(AnalyticsEvent.ReviewPromptRequested)
      val now = clock.now()
      nullOnFailure(Log, "Spending the review prompt failed") {
        store.update { it.copy(promptCount = it.promptCount + 1, lastPromptAt = now) }
      }
    }
  }

  override fun setAutomation(on: Boolean) {
    locked {
      automation = on
      if (on) ready = false
    }
  }

  private fun holdOff() {
    locked {
      heldOff = true
      ready = false
    }
  }

  private suspend fun count(onScreen: Boolean) {
    val now = clock.now()
    val counted =
      nullOnFailure(Log, "Counting a save toward the review prompt failed") {
        store.update { it.copy(saves = it.saves + 1, firstSaveAt = it.firstSaveAt ?: now) }
      } ?: return
    if (onScreen && !automation && !heldOff && shouldAskForReview(counted, now, askedThisSession)) ready = true
  }

  // Undispatched, so a call that finds the lock free takes it before returning, and the mutex is
  // fair, so calls made one after another take it in that order: a close waits for the count before it.
  private fun locked(block: suspend () -> Unit) {
    scope.launch(start = CoroutineStart.UNDISPATCHED) { lock.withLock { block() } }
  }
}
