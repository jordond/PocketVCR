package com.pocketvcr.feature.membership.domain

import com.pocketvcr.core.data.analytics.Analytics
import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.domain.review.ReviewPrompter
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.PurchaseFrom
import com.pocketvcr.core.model.analytics.PurchaseOutcome
import com.pocketvcr.core.model.analytics.counted
import com.pocketvcr.core.model.store.BillingFailure
import com.pocketvcr.core.model.store.BillingPurchaseOutcome
import com.pocketvcr.core.model.store.StoreItem
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Buys an item the same way on every page that sells one and in the members-only sheet, so they cannot drift apart.
 * Each of them has its own instance.
 */
@Inject
internal class PurchaseController(
  private val repository: MembershipRepository,
  private val analytics: Analytics,
  private val reviews: ReviewPrompter,
) {
  private val current = MutableStateFlow<PurchaseState>(PurchaseState.Idle)

  /**
   * Counted with nothing about why.
   */
  fun pricesFailed() = analytics.track(AnalyticsEvent.PricesFailed)

  /**
   * Counted by the item, never by the price it showed.
   */
  fun viewed(item: StoreItem) = analytics.track(AnalyticsEvent.StoreItemViewed(item.counted))

  val purchase: StateFlow<PurchaseState> = current.asStateFlow()

  /**
   * True when [item] was bought, which the caller celebrates. A cancelled purchase shows nothing.
   */
  suspend fun buy(
    item: StoreItem,
    from: PurchaseFrom = item.page,
  ): Boolean {
    if (current.value == PurchaseState.InProgress) return false
    current.value = PurchaseState.InProgress
    analytics.track(AnalyticsEvent.PurchaseStarted(item.counted, from))
    var answered = false
    val result =
      try {
        repository.buy(item).also { answered = true }
      } finally {
        // A purchase cancelled with its caller never answers, and leaves the page as it was before.
        if (!answered) current.value = PurchaseState.Idle
      }
    analytics.track(result.counted(item))
    if (result == BillingPurchaseOutcome.Purchased) reviews.onPurchased()
    current.value = result.notice()?.let(PurchaseState::Notice) ?: PurchaseState.Idle
    return result == BillingPurchaseOutcome.Purchased
  }

  fun dismiss() {
    if (current.value is PurchaseState.Notice) current.value = PurchaseState.Idle
  }
}

private fun BillingPurchaseOutcome.notice(): PurchaseNotice? =
  when (this) {
    BillingPurchaseOutcome.Purchased, BillingPurchaseOutcome.Cancelled -> {
      null
    }
    BillingPurchaseOutcome.Pending -> {
      PurchaseNotice.OnHold
    }
    is BillingPurchaseOutcome.Failed -> {
      when (failure) {
        BillingFailure.Network -> PurchaseNotice.Network
        BillingFailure.Store -> PurchaseNotice.Store
        BillingFailure.NotAllowed -> PurchaseNotice.NotAllowed
        BillingFailure.Unavailable -> PurchaseNotice.Unavailable
      }
    }
  }

/**
 * A purchase starts on this page unless the members-only sheet started it.
 */
internal val StoreItem.page: PurchaseFrom
  get() =
    when (this) {
      StoreItem.Card -> PurchaseFrom.CardPage
      StoreItem.OwnTheStore -> PurchaseFrom.Own
      is StoreItem.Bundle, is StoreItem.OfPack -> PurchaseFrom.PackPage
    }

private fun BillingPurchaseOutcome.counted(item: StoreItem): AnalyticsEvent.PurchaseFinished =
  when (this) {
    BillingPurchaseOutcome.Purchased -> {
      AnalyticsEvent.PurchaseFinished(item.counted, PurchaseOutcome.Bought)
    }
    BillingPurchaseOutcome.Cancelled -> {
      AnalyticsEvent.PurchaseFinished(item.counted, PurchaseOutcome.Cancelled)
    }
    BillingPurchaseOutcome.Pending -> {
      AnalyticsEvent.PurchaseFinished(item.counted, PurchaseOutcome.OnHold)
    }
    is BillingPurchaseOutcome.Failed -> {
      AnalyticsEvent.PurchaseFinished(
        item.counted,
        PurchaseOutcome.Failed,
        failure.counted,
      )
    }
  }
