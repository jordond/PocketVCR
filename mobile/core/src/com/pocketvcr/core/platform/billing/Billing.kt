package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.di.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.jvm.JvmInline
import kotlin.time.Instant

/** A product's identifier in the App Store and Google Play. */
@JvmInline
value class ProductId(
  val value: String,
)

/** What a purchase unlocks, as named in the RevenueCat dashboard. */
@JvmInline
value class EntitlementId(
  val value: String,
)

/** A price as the store words it for the customer's storefront, for example "$7.99". */
@JvmInline
value class DisplayPrice(
  val formatted: String,
)

/**
 * The customer's anonymous ID in RevenueCat. Settings shows it as the Support ID, so a privacy
 * request can name the records it is about.
 */
@JvmInline
value class AppUserId(
  val value: String,
)

data class Product(
  val id: ProductId,
  val price: DisplayPrice,
)

enum class BillingFailure {
  /** This platform has no store, or the product is not on sale. */
  Unavailable,

  /** The device or the account may not buy, for example under parental controls. */
  NotAllowed,
  Network,
  Store,
}

sealed interface PurchaseResult {
  data object Purchased : PurchaseResult

  data object Cancelled : PurchaseResult

  /** The store took the order and has not been paid yet. The entitlement arrives later, if at all. */
  data object Pending : PurchaseResult

  data class Failed(
    val failure: BillingFailure,
  ) : PurchaseResult
}

/** What the customer holds, each with the time the store says it was first bought, where it says. */
data class Entitlements(
  val purchasedAt: Map<EntitlementId, Instant?> = emptyMap(),
) {
  operator fun contains(id: EntitlementId): Boolean = id in purchasedAt

  companion object {
    val None = Entitlements()
  }
}

sealed interface RestoreResult {
  data class Restored(
    val entitlements: Entitlements,
  ) : RestoreResult

  data class Failed(
    val failure: BillingFailure,
  ) : RestoreResult
}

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

internal expect fun platformBilling(): Billing

@BindingContainer
@ContributesTo(AppScope::class)
internal object BillingModule {
  @Provides
  @SingleIn(AppScope::class)
  fun provideBilling(): Billing = platformBilling()
}

internal object NoBilling : Billing {
  override val available: Boolean = false

  override val appUserId: AppUserId? = null

  override val entitlements: StateFlow<Entitlements?> = MutableStateFlow(null)

  override suspend fun products(ids: List<ProductId>): List<Product> = emptyList()

  override suspend fun purchase(id: ProductId): PurchaseResult = PurchaseResult.Failed(BillingFailure.Unavailable)

  override suspend fun restore(): RestoreResult = RestoreResult.Failed(BillingFailure.Unavailable)
}
