package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.model.store.AppUserId
import com.pocketvcr.core.model.store.BillingPurchaseOutcome
import com.pocketvcr.core.model.store.ProductId
import kotlinx.coroutines.flow.MutableStateFlow

internal class FakeBilling(
  override val available: Boolean = true,
  override val appUserId: AppUserId? = null,
  var onSale: List<PricedProduct>? = emptyList(),
  var purchaseOutcome: BillingPurchaseOutcome = BillingPurchaseOutcome.Purchased,
  var restoreOutcome: BillingRestoreOutcome = BillingRestoreOutcome.Restored(Entitlements.None),
) : Billing {
  override val entitlements = MutableStateFlow<Entitlements?>(null)

  val purchased = mutableListOf<ProductId>()

  /**
   * Runs before a purchase answers, as the store's own news of it does.
   */
  var onPurchase: () -> Unit = {}

  /**
   * Runs before a restore answers, as the store's own news of it does.
   */
  var onRestore: () -> Unit = {}
  var restores = 0

  override suspend fun products(ids: List<ProductId>): List<PricedProduct>? = onSale?.filter { it.id in ids }

  override suspend fun purchase(id: ProductId): BillingPurchaseOutcome {
    purchased += id
    onPurchase()
    return purchaseOutcome
  }

  override suspend fun restore(): BillingRestoreOutcome {
    restores++
    onRestore()
    return restoreOutcome
  }
}
