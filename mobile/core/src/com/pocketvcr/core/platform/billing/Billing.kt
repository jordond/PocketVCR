package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.di.MainDispatcher
import com.pocketvcr.core.model.store.AppUserId
import com.pocketvcr.core.model.store.BillingFailure
import com.pocketvcr.core.model.store.BillingPurchaseOutcome
import com.pocketvcr.core.model.store.ProductId
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

internal interface Billing {
  /**
   * False on desktop and web.
   */
  val available: Boolean

  /**
   * Null where nothing can be bought, since there is no RevenueCat customer to name.
   */
  val appUserId: AppUserId?

  /**
   * Null until the store says, so offline too. A caller that must remember a purchase keeps its own copy.
   */
  val entitlements: StateFlow<Entitlements?>

  /**
   * Null when the store did not answer. Leaves out products the store does not know.
   */
  suspend fun products(ids: List<ProductId>): List<PricedProduct>?

  suspend fun purchase(id: ProductId): BillingPurchaseOutcome

  /**
   * Call only when the customer asks.
   */
  suspend fun restore(): BillingRestoreOutcome
}

/**
 * Reads [choice] only in a development build that can sell. [main] is the thread a store that registers
 * for the app's lifecycle is configured on.
 */
internal expect fun platformBilling(
  choice: BillingEnvironmentChoice,
  scope: CoroutineScope,
  main: CoroutineDispatcher,
): Billing

@BindingContainer
@ContributesTo(AppScope::class)
internal object BillingBindings {
  @Provides
  @SingleIn(AppScope::class)
  fun provideBilling(
    choice: BillingEnvironmentChoice,
    scope: CoroutineScope,
    @MainDispatcher main: CoroutineDispatcher,
  ): Billing = platformBilling(choice, scope, main)
}

internal object NoBilling : Billing {
  override val available: Boolean = false

  override val appUserId: AppUserId? = null

  override val entitlements: StateFlow<Entitlements?> = MutableStateFlow(null)

  override suspend fun products(ids: List<ProductId>): List<PricedProduct> = emptyList()

  override suspend fun purchase(id: ProductId): BillingPurchaseOutcome =
    BillingPurchaseOutcome.Failed(BillingFailure.Unavailable)

  override suspend fun restore(): BillingRestoreOutcome = BillingRestoreOutcome.Failed(BillingFailure.Unavailable)
}
