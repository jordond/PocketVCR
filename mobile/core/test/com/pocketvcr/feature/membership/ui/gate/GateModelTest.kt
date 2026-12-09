package com.pocketvcr.feature.membership.ui.gate

import com.pocketvcr.core.data.analytics.FakeAnalytics
import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.membership.GateAnswer
import com.pocketvcr.core.domain.membership.GateAside
import com.pocketvcr.core.domain.membership.GateRequests
import com.pocketvcr.core.domain.review.FakeReviewPrompter
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.GateKind
import com.pocketvcr.core.model.analytics.GateOutcome
import com.pocketvcr.core.model.analytics.PurchaseFrom
import com.pocketvcr.core.model.analytics.PurchaseOutcome
import com.pocketvcr.core.model.analytics.ScreenKind
import com.pocketvcr.core.model.membership.Gate
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.BillingPurchaseOutcome
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.feature.membership.domain.PurchaseController
import com.pocketvcr.feature.membership.domain.PurchaseNotice
import com.pocketvcr.feature.membership.domain.PurchaseState
import com.pocketvcr.feature.membership.ui.ItemOffer
import com.pocketvcr.feature.membership.ui.SaleController
import com.pocketvcr.testing.ModelTest
import com.pocketvcr.testing.collected
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val Price = DisplayPrice("$4.99")

class GateModelTest : ModelTest() {
  private var repository = FakeMembershipRepository(prices = FakeMembershipRepository.cardAt(Price))
  private val analytics = FakeAnalytics()
  private var gates = GateRequests()

  private fun TestScope.model() =
    GateModel(
      repository,
      SaleController(repository, PurchaseController(repository, analytics, FakeReviewPrompter())),
      analytics,
      gates,
    ).also {
      runCurrent()
    }

  private fun TestScope.opened(gate: Gate = Gate.Icons) =
    model().also {
      gates.request(gate)
      runCurrent()
    }

  @Test
  fun offer_pricesKnownBefore_isThePriceBeforeTheStoreIsAsked() =
    test {
      repository = FakeMembershipRepository(knownPrices = FakeMembershipRepository.cardAt(Price))
      val model =
        GateModel(
          repository,
          SaleController(repository, PurchaseController(repository, analytics, FakeReviewPrompter())),
          analytics,
          gates,
        )
      val opening = collected(model.state.map { state -> listOfNotNull(state.offer.takeIf { state.gate != null }) })
      runCurrent()

      gates.request(Gate.Icons)
      runCurrent()

      assertEquals(ItemOffer.Buy(Price), opening.first())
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
        gates = GateRequests()
        val state = opened(gate).state.value

        assertEquals(gate, state.gate)
        assertEquals(ItemOffer.Buy(Price), state.offer)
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

      gates.request(Gate.Icons)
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
      repository.purchaseOutcome = BillingPurchaseOutcome.Cancelled
      val model = opened()
      model.buy()
      runCurrent()
      model.close()
      payment.complete(Unit)
      runCurrent()

      gates.request(Gate.Icons)
      runCurrent()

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
      repository.purchaseOutcome = BillingPurchaseOutcome.Cancelled
      val model = opened()

      model.buy()
      runCurrent()

      assertEquals(Gate.Icons, model.state.value.gate)
      assertEquals(ItemOffer.Buy(Price), model.state.value.offer)
    }

  @Test
  fun buy_pending_saysSo() =
    test {
      repository.purchaseOutcome = BillingPurchaseOutcome.Pending
      val model = opened()

      model.buy()
      runCurrent()

      assertEquals(PurchaseState.Notice(PurchaseNotice.OnHold), model.state.value.sale.purchase)
    }

  @Test
  fun gate_countsItsShowingWithTheScreen_andHowItWasClosed() =
    test {
      val model = model()

      model.onTop(ScreenKind.Export)
      gates.request(Gate.Quality)
      gates.request(Gate.Quality)
      runCurrent()
      model.notNow()
      model.close()
      model.onTop(null)
      gates.request(Gate.Icons)
      runCurrent()
      model.close()
      runCurrent()

      assertEquals(
        listOf(
          AnalyticsEvent.GateShown(GateKind.Quality, ScreenKind.Export),
          AnalyticsEvent.GateClosed(GateKind.Quality, GateOutcome.NotNow),
          AnalyticsEvent.GateShown(GateKind.Icons, ScreenKind.Shelf),
          AnalyticsEvent.GateClosed(GateKind.Icons, GateOutcome.Dismissed),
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
          AnalyticsEvent.GateShown(GateKind.Watermark, ScreenKind.Shelf),
          AnalyticsEvent.PurchaseStarted("card", PurchaseFrom.Gate),
          AnalyticsEvent.PurchaseFinished("card", PurchaseOutcome.Bought),
          AnalyticsEvent.GateClosed(GateKind.Watermark, GateOutcome.Bought),
        ),
        analytics.events,
      )
    }

  private fun TestScope.asking(model: GateModel): Deferred<GateAnswer> {
    val answer = async { gates.ask(Gate.MembersPack, GateAside.SaveInSleeve) }
    runCurrent()
    assertEquals(Gate.MembersPack, model.state.value.gate)
    assertEquals(GateAside.SaveInSleeve, model.state.value.aside)
    return answer
  }

  @Test
  fun aside_takenFromTheSheet_closesItCountsANotNowAndAnswersAside() =
    test {
      val model = model()
      val answer = asking(model)

      model.aside()
      runCurrent()

      assertNull(model.state.value.gate)
      assertEquals(GateAnswer.Aside, answer.await())
      assertEquals(
        AnalyticsEvent.GateClosed(GateKind.MembersPack, GateOutcome.NotNow),
        analytics.events.filterIsInstance<AnalyticsEvent.GateClosed>().single(),
      )
    }

  @Test
  fun aside_onASheetWithoutOne_doesNothing() =
    test {
      val model = opened(Gate.MembersPack)

      model.aside()

      assertEquals(Gate.MembersPack, model.state.value.gate)
    }

  @Test
  fun close_ofAnAskedSheet_answersClosed() =
    test {
      val model = model()
      val answer = asking(model)

      model.notNow()
      runCurrent()

      assertEquals(GateAnswer.Closed, answer.await())
    }

  @Test
  fun buy_fromAnAskedSheet_answersJoined() =
    test {
      val model = model()
      val answer = asking(model)

      model.buy()
      runCurrent()

      assertEquals(GateAnswer.Joined, answer.await())
    }

  @Test
  fun standing_aCardArrivesWhileAskedSheetIsOpen_answersJoined() =
    test {
      val model = model()
      val answer = asking(model)

      repository.arrive()
      runCurrent()

      assertEquals(GateAnswer.Joined, answer.await())
    }

  @Test
  fun open_anotherGateOverAnAskedSheet_answersTheFirstClosed() =
    test {
      val model = model()
      val answer = asking(model)

      gates.request(Gate.Icons)
      runCurrent()

      assertEquals(GateAnswer.Closed, answer.await())
      assertEquals(Gate.Icons, model.state.value.gate)
      assertNull(model.state.value.aside)
    }

  @Test
  fun ask_byAMember_answersJoinedWithNoSheet() =
    test {
      repository.arrive()
      val model = model()

      val answer = async { gates.ask(Gate.MembersPack, GateAside.SaveInSleeve) }
      runCurrent()

      assertNull(model.state.value.gate)
      assertEquals(GateAnswer.Joined, answer.await())
    }
}
