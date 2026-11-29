package com.pocketvcr.core.model.store

internal sealed interface BillingPurchaseOutcome {
  data object Purchased : BillingPurchaseOutcome

  data object Cancelled : BillingPurchaseOutcome

  /**
   * The store took the order and has not been paid yet. The entitlement arrives later, if at all.
   */
  data object Pending : BillingPurchaseOutcome

  data class Failed(
    val failure: BillingFailure,
  ) : BillingPurchaseOutcome
}
