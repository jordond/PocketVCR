package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.store.AppUserId
import com.pocketvcr.core.domain.store.BillingFailure
import com.pocketvcr.core.domain.store.Entitlements
import com.pocketvcr.core.domain.store.Product
import com.pocketvcr.core.domain.store.ProductId
import com.pocketvcr.core.domain.store.PurchaseResult
import com.pocketvcr.core.domain.store.RestoreResult
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.jvm.JvmInline
import kotlin.time.Instant

interface Billing {
  /** False where nothing can be bought, which is desktop and web. */
  val available: Boolean

  /** Null where nothing can be bought, because there is no RevenueCat customer to name. */
  val appUserId: AppUserId?

  /**
   * The entitlements the customer holds, or null while the store has not said. It stays null
   * offline and where nothing can be bought, so a caller that must remember a purchase keeps its
   * own copy.
   */
  val entitlements: StateFlow<Entitlements?>

  /**
   * The products among [ids] that are on sale, or null when the store did not answer. A product
   * the store does not know is left out.
   */
  suspend fun products(ids: List<ProductId>): List<Product>?

  suspend fun purchase(id: ProductId): PurchaseResult

  /** Asks the store what this account has bought. Call it only when the customer asks. */
  suspend fun restore(): RestoreResult
}

/** The billing of this platform. [choice] is read only by a development build that can sell. */
internal expect fun platformBilling(
  choice: BillingStoreChoice,
  scope: CoroutineScope,
): Billing

@BindingContainer
@ContributesTo(AppScope::class)
internal object BillingModule {
  @Provides
  @SingleIn(AppScope::class)
  fun provideBilling(
    choice: BillingStoreChoice,
    scope: CoroutineScope,
  ): Billing = platformBilling(choice, scope)
}

internal object NoBilling : Billing {
  override val available: Boolean = false

  override val appUserId: AppUserId? = null

  override val entitlements: StateFlow<Entitlements?> = MutableStateFlow(null)

  override suspend fun products(ids: List<ProductId>): List<Product> = emptyList()

  override suspend fun purchase(id: ProductId): PurchaseResult = PurchaseResult.Failed(BillingFailure.Unavailable)

  override suspend fun restore(): RestoreResult = RestoreResult.Failed(BillingFailure.Unavailable)
}
