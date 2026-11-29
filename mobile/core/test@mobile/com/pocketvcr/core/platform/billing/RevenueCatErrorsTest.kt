package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.model.store.BillingFailure
import com.pocketvcr.core.model.store.BillingPurchaseOutcome
import com.revenuecat.purchases.kmp.models.PurchasesErrorCode
import kotlin.test.Test
import kotlin.test.assertEquals

class RevenueCatErrorsTest {
  @Test
  fun billingPurchaseOutcome_userCancelled_isCancelled() {
    assertEquals(
      BillingPurchaseOutcome.Cancelled,
      billingPurchaseOutcome(PurchasesErrorCode.UnknownError, userCancelled = true),
    )
  }

  @Test
  fun billingPurchaseOutcome_paymentPending_isPending() {
    assertEquals(
      BillingPurchaseOutcome.Pending,
      billingPurchaseOutcome(PurchasesErrorCode.PaymentPendingError, userCancelled = false),
    )
  }

  @Test
  fun billingPurchaseOutcome_alreadyPurchased_isPurchased() {
    assertEquals(
      BillingPurchaseOutcome.Purchased,
      billingPurchaseOutcome(PurchasesErrorCode.ProductAlreadyPurchasedError, userCancelled = false),
    )
  }

  @Test
  fun billingPurchaseOutcome_offline_failsWithNetwork() {
    assertEquals(
      BillingPurchaseOutcome.Failed(BillingFailure.Network),
      billingPurchaseOutcome(PurchasesErrorCode.OfflineConnectionError, userCancelled = false),
    )
  }

  @Test
  fun billingFailure_purchaseNotAllowed_isNotAllowed() {
    assertEquals(BillingFailure.NotAllowed, billingFailure(PurchasesErrorCode.PurchaseNotAllowedError))
  }

  @Test
  fun billingFailure_storeProblem_isStore() {
    assertEquals(BillingFailure.Store, billingFailure(PurchasesErrorCode.StoreProblemError))
  }
}
