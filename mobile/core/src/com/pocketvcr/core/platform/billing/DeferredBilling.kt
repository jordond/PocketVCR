package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.domain.store.AppUserId
import com.pocketvcr.core.domain.store.Entitlements
import com.pocketvcr.core.domain.store.Product
import com.pocketvcr.core.domain.store.ProductId
import com.pocketvcr.core.domain.store.PurchaseResult
import com.pocketvcr.core.domain.store.RestoreResult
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
 * The [Billing] that [make] returns, made in [scope] so that what it needs (a stored choice of
 * store) is read without holding up the start. Until it is made, the customer and the entitlements
 * are unknown, as they are before the store first answers, and every call waits for it. [make]
 * must return a billing that is [available].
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

  override suspend fun products(ids: List<ProductId>): List<Product>? = billing().products(ids)

  override suspend fun purchase(id: ProductId): PurchaseResult = billing().purchase(id)

  override suspend fun restore(): RestoreResult = billing().restore()

  private suspend fun billing(): Billing = made.filterNotNull().first()
}
