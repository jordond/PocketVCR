package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.model.store.AppUserId
import com.pocketvcr.core.model.store.BillingPurchaseOutcome
import com.pocketvcr.core.model.store.ProductId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class DeferredBillingTest {
  private val made = FakeBilling(appUserId = AppUserId("customer"))

  @Test
  fun beforeItIsMade_theCustomerAndEntitlementsAreUnknownAndCallsWait() =
    runTest {
      val gate = CompletableDeferred<Unit>()
      val billing = DeferredBilling(backgroundScope) { gate.await().let { made } }
      val purchase = async { billing.purchase(ProductId("membership_card")) }
      runCurrent()

      assertNull(billing.appUserId)
      assertNull(billing.entitlements.value)
      assertFalse(purchase.isCompleted)

      gate.complete(Unit)

      assertEquals(BillingPurchaseOutcome.Purchased, purchase.await())
      assertEquals(listOf(ProductId("membership_card")), made.purchased)
    }

  @Test
  fun onceMade_itIsTheMadeBillingsCustomerAndEntitlements() =
    runTest {
      val billing = DeferredBilling(backgroundScope) { made }
      runCurrent()

      made.entitlements.value = Entitlements.None
      runCurrent()

      assertEquals(AppUserId("customer"), billing.appUserId)
      assertEquals(Entitlements.None, billing.entitlements.value)
    }
}
