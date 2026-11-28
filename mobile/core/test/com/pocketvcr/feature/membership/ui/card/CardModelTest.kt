package com.pocketvcr.feature.membership.ui.card

import com.pocketvcr.core.domain.analytics.NoAnalytics
import com.pocketvcr.core.domain.config.FakeSeeStore
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.membership.RestoreOutcome
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.StorePrices
import com.pocketvcr.core.domain.review.FakeReviewPrompter
import com.pocketvcr.core.domain.store.BillingFailure
import com.pocketvcr.core.domain.store.DisplayPrice
import com.pocketvcr.core.domain.store.PurchaseResult
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.feature.membership.domain.BuyFlow
import com.pocketvcr.feature.membership.domain.Purchase
import com.pocketvcr.feature.membership.domain.PurchaseNotice
import com.pocketvcr.feature.membership.ui.MembershipModelTest
import com.pocketvcr.feature.membership.ui.Offer
import com.pocketvcr.feature.membership.ui.SaleModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private val Price = DisplayPrice("$4.99")

@OptIn(ExperimentalCoroutinesApi::class)
class CardModelTest : MembershipModelTest() {
  private val repository = FakeMembershipRepository(prices = FakeMembershipRepository.cardAt(Price))

  private val seeStore = FakeSeeStore()

  private fun model() = CardModel(repository, BuyFlow(repository, NoAnalytics, FakeReviewPrompter()), seeStore)

  private fun TestScope.loaded() = model().also { runCurrent() }

  @Test
  fun opened_seesTheStore() =
    test {
      loaded()

      assertEquals(1, seeStore.opened)
    }

  @Test
  fun offer_beforeTheStoreAnswers_isLoading() =
    test {
      assertEquals(Offer.Loading, model().state.value.offer)
    }

  @Test
  fun offer_theCardOnSale_isItsPrice() =
    test {
      assertEquals(Offer.Buy(Price), loaded().state.value.offer)
    }

  @Test
  fun offer_theStoreDoesNotAnswer_isOffline() =
    test {
      repository.prices = null

      assertEquals(Offer.Offline, loaded().state.value.offer)
    }

  @Test
  fun offer_theCardNotOnSale_isNotOnSale() =
    test {
      repository.prices = StorePrices()

      assertEquals(Offer.NotOnSale, loaded().state.value.offer)
    }

  @Test
  fun offer_aMember_isMember() =
    test {
      repository.standing.value = Standing(hasCard = true)

      assertEquals(Offer.Owned, loaded().state.value.offer)
    }

  @Test
  fun offer_anOrderOnHold_isOnHold() =
    test {
      repository.standing.value = Standing(holds = setOf(StoreItem.Card))

      assertEquals(Offer.OnHold, loaded().state.value.offer)
    }

  @Test
  fun loadPrices_afterTheStoreDidNotAnswer_asksAgain() =
    test {
      repository.prices = null
      val model = loaded()
      repository.prices = FakeMembershipRepository.cardAt(Price)

      model.loadPrices()
      runCurrent()

      assertEquals(Offer.Buy(Price), model.state.value.offer)
    }

  @Test
  fun buy_whileThePaymentSheetIsUp_isBuying() =
    test {
      repository.purchaseGate = CompletableDeferred()
      val model = loaded()

      model.buy()
      runCurrent()

      assertEquals(Offer.Buying, model.state.value.offer)
    }

  @Test
  fun buy_twiceWhileThePaymentSheetIsUp_buysOnce() =
    test {
      repository.purchaseGate = CompletableDeferred()
      val model = loaded()

      model.buy()
      runCurrent()
      model.buy()
      runCurrent()

      assertEquals(1, repository.bought.size)
    }

  @Test
  fun buy_purchased_emitsJoinedAndIsAMember() =
    test {
      val model = loaded()
      val events = collected(model.events)

      model.buy()
      runCurrent()

      assertEquals(listOf<SaleModel.Event>(SaleModel.Event.Bought(StoreItem.Card)), events)
      assertEquals(Offer.Owned, model.state.value.offer)
    }

  @Test
  fun buy_cancelled_goesBackToThePrice() =
    test {
      repository.purchaseResult = PurchaseResult.Cancelled
      val model = loaded()
      val events = collected(model.events)

      model.buy()
      runCurrent()

      assertEquals(Offer.Buy(Price), model.state.value.offer)
      assertEquals(Purchase.Idle, model.state.value.purchase)
      assertTrue(events.isEmpty())
    }

  @Test
  fun buy_pending_saysSoAndStaysOnHoldAfterTheNoticeIsClosed() =
    test {
      repository.purchaseResult = PurchaseResult.Pending
      val model = loaded()

      model.buy()
      runCurrent()
      assertEquals(Purchase.Notice(PurchaseNotice.OnHold), model.state.value.purchase)

      model.dismissNotice()
      runCurrent()

      assertEquals(Purchase.Idle, model.state.value.purchase)
      assertEquals(Offer.OnHold, model.state.value.offer)
    }

  @Test
  fun buyAgain_afterAFailure_buysASecondTime() =
    test {
      repository.purchaseResult = PurchaseResult.Failed(BillingFailure.Network)
      val model = loaded()
      model.buy()
      runCurrent()
      assertEquals(Purchase.Notice(PurchaseNotice.Network), model.state.value.purchase)
      repository.purchaseResult = PurchaseResult.Purchased

      model.buyAgain()
      runCurrent()

      assertEquals(2, repository.bought.size)
      assertEquals(Offer.Owned, model.state.value.offer)
    }

  @Test
  fun buy_withNoPrice_doesNothing() =
    test {
      repository.prices = StorePrices()
      val model = loaded()

      model.buy()
      runCurrent()

      assertEquals(0, repository.bought.size)
    }

  @Test
  fun checkHold_theStoreHasNoCard_endsTheHoldSoTheCardCanBeBought() =
    test {
      repository.standing.value = Standing(holds = setOf(StoreItem.Card))
      repository.restoreOutcome = RestoreOutcome.NothingToRestore
      repository.onNothingToRestore = { repository.standing.value = Standing() }
      val model = loaded()

      model.checkHold()
      runCurrent()

      assertEquals(1, repository.restores)
      assertEquals(Offer.Buy(Price), model.state.value.offer)
      assertFalse(model.state.value.checkingHold)
    }

  @Test
  fun checkHold_theCardCameThrough_isAMember() =
    test {
      repository.standing.value = Standing(holds = setOf(StoreItem.Card))
      repository.restoreOutcome = FakeMembershipRepository.CardRestored
      val model = loaded()

      model.checkHold()
      runCurrent()

      assertEquals(Offer.Owned, model.state.value.offer)
    }

  @Test
  fun checkHold_withNoHold_asksTheStoreNothing() =
    test {
      val model = loaded()

      model.checkHold()
      runCurrent()

      assertEquals(0, repository.restores)
    }
}
