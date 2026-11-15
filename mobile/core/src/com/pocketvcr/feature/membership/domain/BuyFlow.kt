package com.pocketvcr.feature.membership.domain

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.core.platform.billing.BillingFailure
import com.pocketvcr.core.platform.billing.PurchaseResult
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
) {
  private val current = MutableStateFlow<Purchase>(Purchase.Idle)

  val purchase: StateFlow<Purchase> = current.asStateFlow()

  /** True when [item] was bought, which the caller celebrates. A cancelled purchase shows nothing. */
  suspend fun buy(item: StoreItem): Boolean {
    if (current.value == Purchase.InProgress) return false
    current.value = Purchase.InProgress
    val result =
      try {
        repository.buy(item)
      } catch (thrown: Throwable) {
        current.value = Purchase.Idle
        throw thrown
      }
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
