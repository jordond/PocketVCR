package com.pocketvcr.feature.membership.domain

import com.pocketvcr.core.domain.analytics.AnalyticsEvent
import com.pocketvcr.core.domain.analytics.BillingFailureKind
import com.pocketvcr.core.domain.analytics.FakeAnalytics
import com.pocketvcr.core.domain.analytics.NoAnalytics
import com.pocketvcr.core.domain.analytics.PurchaseFrom
import com.pocketvcr.core.domain.analytics.PurchaseOutcome
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.review.FakeReviewPrompter
import com.pocketvcr.core.domain.store.BillingFailure
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.PackKind
import com.pocketvcr.core.domain.store.PurchaseResult
import com.pocketvcr.core.domain.store.StoreItem
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BuyFlowTest {
  private val repository = FakeMembershipRepository()
  private val analytics = FakeAnalytics()
  private val reviews = FakeReviewPrompter()
  private val flow = BuyFlow(repository, analytics, reviews)

  private suspend fun joinWith(result: PurchaseResult): Boolean {
    repository.purchaseResult = result
    return flow.buy(StoreItem.Card)
  }

  @Test
  fun join_purchased_isTrueAndIdle() =
    runTest {
      assertTrue(joinWith(PurchaseResult.Purchased))
      assertEquals(Purchase.Idle, flow.purchase.value)
      assertEquals(1, reviews.purchases)
    }

  @Test
  fun join_cancelled_holdsNoReviewOff() =
    runTest {
      joinWith(PurchaseResult.Cancelled)
      assertEquals(0, reviews.purchases)
    }

  @Test
  fun join_cancelled_showsNothing() =
    runTest {
      assertFalse(joinWith(PurchaseResult.Cancelled))
      assertEquals(Purchase.Idle, flow.purchase.value)
    }

  @Test
  fun join_pending_saysTheOrderIsOnHold() =
    runTest {
      assertFalse(joinWith(PurchaseResult.Pending))
      assertEquals(Purchase.Notice(PurchaseNotice.OnHold), flow.purchase.value)
      assertFalse(PurchaseNotice.OnHold.retry)
    }

  @Test
  fun join_failedOnTheNetwork_offersToTryAgain() =
    runTest {
      assertFalse(joinWith(PurchaseResult.Failed(BillingFailure.Network)))
      assertEquals(Purchase.Notice(PurchaseNotice.Network), flow.purchase.value)
      assertTrue(PurchaseNotice.Network.retry)
    }

  @Test
  fun join_failedInTheStore_offersToTryAgain() =
    runTest {
      assertFalse(joinWith(PurchaseResult.Failed(BillingFailure.Store)))
      assertEquals(Purchase.Notice(PurchaseNotice.Store), flow.purchase.value)
      assertTrue(PurchaseNotice.Store.retry)
    }

  @Test
  fun join_notAllowed_hasNothingToTryAgain() =
    runTest {
      assertFalse(joinWith(PurchaseResult.Failed(BillingFailure.NotAllowed)))
      assertEquals(Purchase.Notice(PurchaseNotice.NotAllowed), flow.purchase.value)
      assertFalse(PurchaseNotice.NotAllowed.retry)
    }

  @Test
  fun join_unavailable_hasNothingToTryAgain() =
    runTest {
      assertFalse(joinWith(PurchaseResult.Failed(BillingFailure.Unavailable)))
      assertEquals(Purchase.Notice(PurchaseNotice.Unavailable), flow.purchase.value)
      assertFalse(PurchaseNotice.Unavailable.retry)
    }

  @Test
  fun join_whileOneIsInProgress_doesNotBuyTwice() =
    runTest {
      repository.purchaseGate = CompletableDeferred()
      val first = async { flow.buy(StoreItem.Card) }
      runCurrent()
      assertEquals(Purchase.InProgress, flow.purchase.value)

      assertFalse(flow.buy(StoreItem.Card))
      repository.purchaseGate?.complete(Unit)

      assertTrue(first.await())
      assertEquals(1, repository.bought.size)
    }

  @Test
  fun dismiss_afterANotice_isIdle() =
    runTest {
      joinWith(PurchaseResult.Pending)

      flow.dismiss()

      assertEquals(Purchase.Idle, flow.purchase.value)
    }

  @Test
  fun buy_aPack_buysThatPack() =
    runTest {
      val pack = StoreItem.OfPack(Pack.Betamax)

      assertTrue(flow.buy(pack))

      assertEquals(listOf<StoreItem>(pack), repository.bought)
    }

  @Test
  fun buy_countsTheStartAndHowItEnded_byTheItemAndNeverThePrice() =
    runTest {
      joinWith(PurchaseResult.Failed(BillingFailure.Network))
      repository.purchaseResult = PurchaseResult.Purchased
      flow.dismiss()
      flow.buy(StoreItem.OfPack(Pack.RecRoom), PurchaseFrom.Gate)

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
    flow.viewed(StoreItem.Bundle(PackKind.Decks))
    flow.viewed(StoreItem.OwnTheStore)

    assertEquals(
      listOf<AnalyticsEvent>(
        AnalyticsEvent.StoreItemViewed("bundle:decks"),
        AnalyticsEvent.StoreItemViewed("own_the_store"),
      ),
      analytics.events,
    )
  }
}
