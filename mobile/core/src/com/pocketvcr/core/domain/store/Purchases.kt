package com.pocketvcr.core.domain.store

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
