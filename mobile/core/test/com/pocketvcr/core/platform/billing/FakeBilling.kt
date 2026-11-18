package com.pocketvcr.core.platform.billing

import kotlinx.coroutines.flow.MutableStateFlow

class FakeBilling(
  override val available: Boolean = true,
  override val appUserId: AppUserId? = null,
  var onSale: List<Product>? = emptyList(),
  var purchaseResult: PurchaseResult = PurchaseResult.Purchased,
  var restoreResult: RestoreResult = RestoreResult.Restored(Entitlements.None),
) : Billing {
  override val entitlements = MutableStateFlow<Entitlements?>(null)

  val purchased = mutableListOf<ProductId>()

  /** Runs before a purchase answers, as the store's own news of it does. */
  var onPurchase: () -> Unit = {}

  /** Runs before a restore answers, as the store's own news of it does. */
  var onRestore: () -> Unit = {}
  var restores = 0

  override suspend fun products(ids: List<ProductId>): List<Product>? = onSale?.filter { it.id in ids }

  override suspend fun purchase(id: ProductId): PurchaseResult {
    purchased += id
    onPurchase()
    return purchaseResult
  }

  override suspend fun restore(): RestoreResult {
    restores++
    onRestore()
    return restoreResult
  }
}
