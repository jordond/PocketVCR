package com.pocketvcr.core.platform.billing

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class NoBillingTest {
  private val membership = ProductId("membership")

  @Test
  fun available_isFalse() {
    assertFalse(NoBilling.available)
  }

  @Test
  fun products_anyIds_isEmpty() =
    runTest {
      assertEquals(emptyList(), NoBilling.products(listOf(membership)))
    }

  @Test
  fun purchase_anyProduct_failsAsUnavailable() =
    runTest {
      assertEquals(PurchaseResult.Failed(BillingFailure.Unavailable), NoBilling.purchase(membership))
    }

  @Test
  fun restore_failsAsUnavailable() =
    runTest {
      assertEquals(RestoreResult.Failed(BillingFailure.Unavailable), NoBilling.restore())
    }
}
