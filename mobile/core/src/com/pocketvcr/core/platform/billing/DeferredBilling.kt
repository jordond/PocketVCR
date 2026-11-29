package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.model.store.AppUserId
import com.pocketvcr.core.model.store.BillingPurchaseOutcome
import com.pocketvcr.core.model.store.ProductId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Makes the billing in [scope] so the stored choice of store is read without holding up the start. Until
 * then the customer and entitlements are unknown and every call waits. [make] must return a billing that
 * is [available].
 */
internal class DeferredBilling(
  scope: CoroutineScope,
  make: suspend () -> Billing,
) : Billing {
  private val made = MutableStateFlow<Billing?>(null)

  init {
    scope.launch { made.value = make() }
  }

  override val available: Boolean = true

  override val appUserId: AppUserId? get() = made.value?.appUserId

  override val entitlements: StateFlow<Entitlements?> =
    flow { emitAll(billing().entitlements) }.stateIn(scope, SharingStarted.Eagerly, null)

  override suspend fun products(ids: List<ProductId>): List<PricedProduct>? = billing().products(ids)

  override suspend fun purchase(id: ProductId): BillingPurchaseOutcome = billing().purchase(id)

  override suspend fun restore(): BillingRestoreOutcome = billing().restore()

  private suspend fun billing(): Billing = made.filterNotNull().first()
}
