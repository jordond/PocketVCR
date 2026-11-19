package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.domain.store.BillingFailure
import com.pocketvcr.core.domain.store.PurchaseResult
import com.revenuecat.purchases.kmp.models.PurchasesErrorCode
import kotlin.test.Test
import kotlin.test.assertEquals

class RevenueCatErrorsTest {
  @Test
  fun purchaseResult_userCancelled_isCancelled() {
    assertEquals(PurchaseResult.Cancelled, purchaseResult(PurchasesErrorCode.UnknownError, userCancelled = true))
  }

  @Test
  fun purchaseResult_paymentPending_isPending() {
    assertEquals(PurchaseResult.Pending, purchaseResult(PurchasesErrorCode.PaymentPendingError, userCancelled = false))
  }

  @Test
  fun purchaseResult_alreadyPurchased_isPurchased() {
    assertEquals(
      PurchaseResult.Purchased,
      purchaseResult(PurchasesErrorCode.ProductAlreadyPurchasedError, userCancelled = false),
    )
  }

  @Test
  fun purchaseResult_offline_failsWithNetwork() {
    assertEquals(
      PurchaseResult.Failed(BillingFailure.Network),
      purchaseResult(PurchasesErrorCode.OfflineConnectionError, userCancelled = false),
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
