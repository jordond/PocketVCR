package com.pocketvcr.feature.membership.domain

import com.pocketvcr.core.data.analytics.FakeAnalytics
import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.review.FakeReviewPrompter
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.BillingFailureKind
import com.pocketvcr.core.model.analytics.PurchaseFrom
import com.pocketvcr.core.model.analytics.PurchaseOutcome
import com.pocketvcr.core.model.store.BillingFailure
import com.pocketvcr.core.model.store.BillingPurchaseOutcome
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.PackKind
import com.pocketvcr.core.model.store.StoreItem
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PurchaseControllerTest {
  private val repository = FakeMembershipRepository()
  private val analytics = FakeAnalytics()
  private val reviews = FakeReviewPrompter()
  private val controller = PurchaseController(repository, analytics, reviews)

  private suspend fun joinWith(result: BillingPurchaseOutcome): Boolean {
    repository.purchaseOutcome = result
    return controller.buy(StoreItem.Card)
  }

  @Test
  fun join_purchased_isTrueAndIdle() =
    runTest {
      assertTrue(joinWith(BillingPurchaseOutcome.Purchased))
      assertEquals(PurchaseState.Idle, controller.purchase.value)
      assertEquals(1, reviews.purchases)
    }

  @Test
  fun join_cancelled_holdsNoReviewOff() =
    runTest {
      joinWith(BillingPurchaseOutcome.Cancelled)
      assertEquals(0, reviews.purchases)
    }

  @Test
  fun join_cancelled_showsNothing() =
    runTest {
      assertFalse(joinWith(BillingPurchaseOutcome.Cancelled))
      assertEquals(PurchaseState.Idle, controller.purchase.value)
    }

  @Test
  fun join_pending_saysTheOrderIsOnHold() =
    runTest {
      assertFalse(joinWith(BillingPurchaseOutcome.Pending))
      assertEquals(PurchaseState.Notice(PurchaseNotice.OnHold), controller.purchase.value)
      assertFalse(PurchaseNotice.OnHold.retry)
    }

  @Test
  fun join_failedOnTheNetwork_offersToTryAgain() =
    runTest {
      assertFalse(joinWith(BillingPurchaseOutcome.Failed(BillingFailure.Network)))
      assertEquals(PurchaseState.Notice(PurchaseNotice.Network), controller.purchase.value)
      assertTrue(PurchaseNotice.Network.retry)
    }

  @Test
  fun join_failedInTheStore_offersToTryAgain() =
    runTest {
      assertFalse(joinWith(BillingPurchaseOutcome.Failed(BillingFailure.Store)))
      assertEquals(PurchaseState.Notice(PurchaseNotice.Store), controller.purchase.value)
      assertTrue(PurchaseNotice.Store.retry)
    }

  @Test
  fun join_notAllowed_hasNothingToTryAgain() =
    runTest {
      assertFalse(joinWith(BillingPurchaseOutcome.Failed(BillingFailure.NotAllowed)))
      assertEquals(PurchaseState.Notice(PurchaseNotice.NotAllowed), controller.purchase.value)
      assertFalse(PurchaseNotice.NotAllowed.retry)
    }

  @Test
  fun join_unavailable_hasNothingToTryAgain() =
    runTest {
      assertFalse(joinWith(BillingPurchaseOutcome.Failed(BillingFailure.Unavailable)))
      assertEquals(PurchaseState.Notice(PurchaseNotice.Unavailable), controller.purchase.value)
      assertFalse(PurchaseNotice.Unavailable.retry)
    }

  @Test
  fun join_whileOneIsInProgress_doesNotBuyTwice() =
    runTest {
      repository.purchaseGate = CompletableDeferred()
      val first = async { controller.buy(StoreItem.Card) }
      runCurrent()
      assertEquals(PurchaseState.InProgress, controller.purchase.value)

      assertFalse(controller.buy(StoreItem.Card))
      repository.purchaseGate?.complete(Unit)

      assertTrue(first.await())
      assertEquals(1, repository.bought.size)
    }

  @Test
  fun dismiss_afterANotice_isIdle() =
    runTest {
      joinWith(BillingPurchaseOutcome.Pending)

      controller.dismiss()

      assertEquals(PurchaseState.Idle, controller.purchase.value)
    }

  @Test
  fun buy_aPack_buysThatPack() =
    runTest {
      val pack = StoreItem.OfPack(Pack.Betamax)

      assertTrue(controller.buy(pack))

      assertEquals(listOf<StoreItem>(pack), repository.bought)
    }

  @Test
  fun buy_countsTheStartAndHowItEnded_byTheItemAndNeverThePrice() =
    runTest {
      joinWith(BillingPurchaseOutcome.Failed(BillingFailure.Network))
      repository.purchaseOutcome = BillingPurchaseOutcome.Purchased
      controller.dismiss()
      controller.buy(StoreItem.OfPack(Pack.RecRoom), PurchaseFrom.Gate)

      assertEquals(
        listOf(
          AnalyticsEvent.PurchaseStarted("card", PurchaseFrom.CardPage),
          AnalyticsEvent.PurchaseFinished("card", PurchaseOutcome.Failed, BillingFailureKind.Network),
          AnalyticsEvent.PurchaseStarted("pack:RecRoom", PurchaseFrom.Gate),
          AnalyticsEvent.PurchaseFinished("pack:RecRoom", PurchaseOutcome.Bought),
        ),
        analytics.events,
      )
    }

  @Test
  fun viewed_countsTheItem() {
    controller.viewed(StoreItem.Bundle(PackKind.Decks))
    controller.viewed(StoreItem.OwnTheStore)

    assertEquals(
      listOf<AnalyticsEvent>(
        AnalyticsEvent.StoreItemViewed("bundle:decks"),
        AnalyticsEvent.StoreItemViewed("own_the_store"),
      ),
      analytics.events,
    )
  }
}
