package com.pocketvcr.feature.membership.domain

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.analytics.Analytics
import com.pocketvcr.core.domain.analytics.AnalyticsEvent
import com.pocketvcr.core.domain.analytics.PurchaseFrom
import com.pocketvcr.core.domain.analytics.PurchaseOutcome
import com.pocketvcr.core.domain.analytics.counted
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.review.ReviewPrompter
import com.pocketvcr.core.domain.store.BillingFailure
import com.pocketvcr.core.domain.store.PurchaseResult
import com.pocketvcr.core.domain.store.StoreItem
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A purchase that did not end with the item, which is said in a dialog. */
internal enum class PurchaseNotice(
  /** Whether trying again could end differently. */
  val retry: Boolean,
) {
  OnHold(retry = false),
  Network(retry = true),
  Store(retry = true),
  NotAllowed(retry = false),
  Unavailable(retry = false),
}

@Immutable
internal sealed interface Purchase {
  data object Idle : Purchase

  /** The system's payment sheet is up. */
  data object InProgress : Purchase

  data class Notice(
    val notice: PurchaseNotice,
  ) : Purchase
}

/**
 * Buying an item, as every page that sells one and the members-only sheet show it, so they cannot
 * drift apart. Each of them has its own.
 */
@Inject
internal class BuyFlow(
  private val repository: MembershipRepository,
  private val analytics: Analytics,
  private val reviews: ReviewPrompter,
) {
  private val current = MutableStateFlow<Purchase>(Purchase.Idle)

  /** The store gave no prices to a page that sells, counted with nothing about why. */
  fun pricesFailed() = analytics.track(AnalyticsEvent.PricesFailed)

  /** The page of [item] is in front. Counted by the item, never by the price it showed. */
  fun viewed(item: StoreItem) = analytics.track(AnalyticsEvent.StoreItemViewed(item.counted))

  val purchase: StateFlow<Purchase> = current.asStateFlow()

  /** True when [item] was bought, which the caller celebrates. A cancelled purchase shows nothing. */
  suspend fun buy(
    item: StoreItem,
    from: PurchaseFrom = item.page,
  ): Boolean {
    if (current.value == Purchase.InProgress) return false
    current.value = Purchase.InProgress
    analytics.track(AnalyticsEvent.PurchaseStarted(item.counted, from))
    val result =
      try {
        repository.buy(item)
      } catch (thrown: Throwable) {
        current.value = Purchase.Idle
        throw thrown
      }
    analytics.track(result.counted(item))
    if (result == PurchaseResult.Purchased) reviews.onPurchased()
    current.value = result.notice()?.let(Purchase::Notice) ?: Purchase.Idle
    return result == PurchaseResult.Purchased
  }

  fun dismiss() {
    if (current.value is Purchase.Notice) current.value = Purchase.Idle
  }
}

private fun PurchaseResult.notice(): PurchaseNotice? =
  when (this) {
    PurchaseResult.Purchased, PurchaseResult.Cancelled -> {
      null
    }
    PurchaseResult.Pending -> {
      PurchaseNotice.OnHold
    }
    is PurchaseResult.Failed -> {
      when (failure) {
        BillingFailure.Network -> PurchaseNotice.Network
        BillingFailure.Store -> PurchaseNotice.Store
        BillingFailure.NotAllowed -> PurchaseNotice.NotAllowed
        BillingFailure.Unavailable -> PurchaseNotice.Unavailable
      }
    }
  }

/** The page that sells [this], which is where a purchase starts unless the members-only sheet started it. */
private val StoreItem.page: PurchaseFrom
  get() =
    when (this) {
      StoreItem.Card -> PurchaseFrom.CardPage
      StoreItem.OwnTheStore -> PurchaseFrom.Own
      is StoreItem.Bundle, is StoreItem.OfPack -> PurchaseFrom.PackPage
    }

private fun PurchaseResult.counted(item: StoreItem): AnalyticsEvent.PurchaseFinished =
  when (this) {
    PurchaseResult.Purchased -> AnalyticsEvent.PurchaseFinished(item.counted, PurchaseOutcome.Bought)
    PurchaseResult.Cancelled -> AnalyticsEvent.PurchaseFinished(item.counted, PurchaseOutcome.Cancelled)
    PurchaseResult.Pending -> AnalyticsEvent.PurchaseFinished(item.counted, PurchaseOutcome.OnHold)
    is PurchaseResult.Failed -> AnalyticsEvent.PurchaseFinished(item.counted, PurchaseOutcome.Failed, failure.counted)
  }
