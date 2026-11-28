package com.pocketvcr.feature.membership.ui.gate

import com.pocketvcr.core.domain.analytics.AnalyticsEvent
import com.pocketvcr.core.domain.analytics.FakeAnalytics
import com.pocketvcr.core.domain.analytics.GateKind
import com.pocketvcr.core.domain.analytics.GateOutcome
import com.pocketvcr.core.domain.analytics.NoAnalytics
import com.pocketvcr.core.domain.analytics.PurchaseFrom
import com.pocketvcr.core.domain.analytics.PurchaseOutcome
import com.pocketvcr.core.domain.analytics.Screen
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.membership.Gate
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.review.FakeReviewPrompter
import com.pocketvcr.core.domain.store.DisplayPrice
import com.pocketvcr.core.domain.store.PurchaseResult
import com.pocketvcr.feature.membership.domain.BuyFlow
import com.pocketvcr.feature.membership.domain.Purchase
import com.pocketvcr.feature.membership.domain.PurchaseNotice
import com.pocketvcr.feature.membership.ui.MembershipModelTest
import com.pocketvcr.feature.membership.ui.Offer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val Price = DisplayPrice("$4.99")

@OptIn(ExperimentalCoroutinesApi::class)
class GateModelTest : MembershipModelTest() {
  private var repository = FakeMembershipRepository(prices = FakeMembershipRepository.cardAt(Price))
  private val analytics = FakeAnalytics()

  private fun TestScope.model() =
    GateModel(repository, BuyFlow(repository, analytics, FakeReviewPrompter()), analytics).also {
      runCurrent()
    }

  private fun TestScope.opened(gate: Gate = Gate.Shelf) =
    model().also {
      it.open(gate)
      runCurrent()
    }

  @Test
  fun state_beforeAGate_isClosedAndAsksTheStoreNothing() =
    test {
      assertNull(model().state.value.gate)
      assertEquals(0, repository.priceRequests)
    }

  @Test
  fun open_eachGate_showsThatGateWithThePrice() =
    test {
      Gate.entries.forEach { gate ->
        val state = opened(gate).state.value

        assertEquals(gate, state.gate)
        assertEquals(Offer.Buy(Price), state.offer)
      }
    }

  @Test
  fun open_whereNothingIsSold_isClosedForBusinessAndAsksNoPrice() =
    test {
      repository = FakeMembershipRepository(storeOpen = false)

      val state = opened(Gate.Quality).state.value

      assertEquals(Gate.Quality, state.gate)
      assertFalse(state.storeOpen)
      assertEquals(0, repository.priceRequests)
    }

  @Test
  fun open_aSecondTime_keepsThePriceItHas() =
    test {
      val model = opened()
      model.close()

      model.open(Gate.Icons)
      runCurrent()

      assertEquals(1, repository.priceRequests)
    }

  @Test
  fun open_forAMember_staysClosed() =
    test {
      repository.standing.value = Standing(hasCard = true)

      assertNull(opened().state.value.gate)
    }

  @Test
  fun close_whenOpen_closes() =
    test {
      val model = opened()

      model.close()

      assertNull(model.state.value.gate)
    }

  @Test
  fun close_whileThePaymentSheetIsUp_closesAndStillCelebratesThePurchase() =
    test {
      val payment = CompletableDeferred<Unit>()
      repository.purchaseGate = payment
      val model = opened()
      val events = collected(model.events)
      model.buy()
      runCurrent()

      model.close()
      assertNull(model.state.value.gate)
      payment.complete(Unit)
      runCurrent()

      assertEquals(listOf<GateModel.Event>(GateModel.Event.Joined), events)
    }

  @Test
  fun open_afterADismissWhileBuyingWasCancelled_opensAgain() =
    test {
      val payment = CompletableDeferred<Unit>()
      repository.purchaseGate = payment
      repository.purchaseResult = PurchaseResult.Cancelled
      val model = opened()
      model.buy()
      runCurrent()
      model.close()
      payment.complete(Unit)
      runCurrent()

      model.open(Gate.Icons)

      assertEquals(Gate.Icons, model.state.value.gate)
    }

  @Test
  fun standing_aCardArrivesWhileTheSheetIsOpen_closesIt() =
    test {
      val model = opened()

      repository.arrive()
      runCurrent()

      assertNull(model.state.value.gate)
    }

  @Test
  fun buy_purchased_closesAndEmitsJoined() =
    test {
      val model = opened()
      val events = collected(model.events)

      model.buy()
      runCurrent()

      assertNull(model.state.value.gate)
      assertEquals(listOf<GateModel.Event>(GateModel.Event.Joined), events)
      assertTrue(repository.standing.value.isMember)
    }

  @Test
  fun buy_cancelled_staysOpenWithThePrice() =
    test {
      repository.purchaseResult = PurchaseResult.Cancelled
      val model = opened()

      model.buy()
      runCurrent()

      assertEquals(Gate.Shelf, model.state.value.gate)
      assertEquals(Offer.Buy(Price), model.state.value.offer)
    }

  @Test
  fun buy_pending_saysSo() =
    test {
      repository.purchaseResult = PurchaseResult.Pending
      val model = opened()

      model.buy()
      runCurrent()

      assertEquals(Purchase.Notice(PurchaseNotice.OnHold), model.state.value.purchase)
    }

  @Test
  fun gate_countsItsShowingWithTheScreen_andHowItWasClosed() =
    test {
      val model = model()

      model.open(Gate.Quality, Screen.Export)
      model.open(Gate.Quality, Screen.Export)
      model.notNow()
      model.close()
      model.open(Gate.Shelf)
      model.close()
      runCurrent()

      assertEquals(
        listOf(
          AnalyticsEvent.GateShown(GateKind.Quality, Screen.Export),
          AnalyticsEvent.GateClosed(GateKind.Quality, GateOutcome.NotNow),
          AnalyticsEvent.GateShown(GateKind.Shelf, Screen.Shelf),
          AnalyticsEvent.GateClosed(GateKind.Shelf, GateOutcome.Dismissed),
        ),
        analytics.events,
      )
    }

  @Test
  fun buy_fromTheGate_countsThePurchaseAsTheGates_andTheGateAsBought() =
    test {
      val model = opened(Gate.Watermark)

      model.buy()
      runCurrent()

      assertEquals(
        listOf(
          AnalyticsEvent.GateShown(GateKind.Watermark, Screen.Shelf),
          AnalyticsEvent.PurchaseStarted("card", PurchaseFrom.Gate),
          AnalyticsEvent.PurchaseFinished("card", PurchaseOutcome.Bought),
          AnalyticsEvent.GateClosed(GateKind.Watermark, GateOutcome.Bought),
        ),
        analytics.events,
      )
    }
}
