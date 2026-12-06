package com.pocketvcr.feature.membership.ui.card

import com.pocketvcr.core.data.analytics.NoAnalytics
import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.data.tape.FakeTapeRepository
import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.domain.config.FakeSeeStore
import com.pocketvcr.core.domain.review.FakeReviewPrompter
import com.pocketvcr.core.domain.tape.play.DefaultSettleFrame
import com.pocketvcr.core.domain.tape.sleeve.FakeTapeLabels
import com.pocketvcr.core.model.membership.RestoreOutcome
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.BillingFailure
import com.pocketvcr.core.model.store.BillingPurchaseOutcome
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.store.StorePrices
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.video.FakeVideoDownloads
import com.pocketvcr.feature.membership.domain.PurchaseController
import com.pocketvcr.feature.membership.domain.PurchaseNotice
import com.pocketvcr.feature.membership.domain.PurchaseState
import com.pocketvcr.feature.membership.ui.ItemOffer
import com.pocketvcr.feature.membership.ui.SaleController
import com.pocketvcr.testing.ModelTest
import com.pocketvcr.testing.collected
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

private val Price = DisplayPrice("$4.99")

class CardModelTest : ModelTest() {
  private val repository = FakeMembershipRepository(prices = FakeMembershipRepository.cardAt(Price))

  private val seeStore = FakeSeeStore()
  private val tapes = FakeTapeRepository()
  private val pictures = FakeTapeLabels()
  private val settleFrame = DefaultSettleFrame(tapes, FakeVideoProber(), FakeVideoDownloads())

  private fun model(repository: FakeMembershipRepository = this.repository) =
    CardModel(
      repository,
      SaleController(repository, PurchaseController(repository, NoAnalytics, FakeReviewPrompter())),
      tapes,
      pictures,
      settleFrame,
      seeStore,
    )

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
      assertEquals(ItemOffer.Loading, model().state.value.offer)
    }

  @Test
  fun offer_pricesKnownBefore_isThePriceFromTheFirstFrame() =
    test {
      val model = model(FakeMembershipRepository(knownPrices = FakeMembershipRepository.cardAt(Price)))

      assertEquals(ItemOffer.Buy(Price), model.state.value.offer)
    }

  @Test
  fun offer_theCardOnSale_isItsPrice() =
    test {
      assertEquals(ItemOffer.Buy(Price), loaded().state.value.offer)
    }

  @Test
  fun offer_theStoreDoesNotAnswer_isOffline() =
    test {
      repository.prices = null

      assertEquals(ItemOffer.Offline, loaded().state.value.offer)
    }

  @Test
  fun offer_theCardNotOnSale_isNotOnSale() =
    test {
      repository.prices = StorePrices()

      assertEquals(ItemOffer.NotOnSale, loaded().state.value.offer)
    }

  @Test
  fun offer_aMember_isMember() =
    test {
      repository.standing.value = Standing(hasCard = true)

      assertEquals(ItemOffer.Owned, loaded().state.value.offer)
    }

  @Test
  fun offer_anOrderOnHold_isOnHold() =
    test {
      repository.standing.value = Standing(holds = setOf(StoreItem.Card))

      assertEquals(ItemOffer.OnHold, loaded().state.value.offer)
    }

  @Test
  fun loadPrices_afterTheStoreDidNotAnswer_asksAgain() =
    test {
      repository.prices = null
      val model = loaded()
      repository.prices = FakeMembershipRepository.cardAt(Price)

      model.loadPrices()
      runCurrent()

      assertEquals(ItemOffer.Buy(Price), model.state.value.offer)
    }

  @Test
  fun buy_whileThePaymentSheetIsUp_isBuying() =
    test {
      repository.purchaseGate = CompletableDeferred()
      val model = loaded()

      model.buy()
      runCurrent()

      assertEquals(ItemOffer.Buying, model.state.value.offer)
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

      assertEquals(listOf<CardModel.Event>(CardModel.Event.Bought), events)
      assertEquals(ItemOffer.Owned, model.state.value.offer)
    }

  @Test
  fun buy_cancelled_goesBackToThePrice() =
    test {
      repository.purchaseOutcome = BillingPurchaseOutcome.Cancelled
      val model = loaded()
      val events = collected(model.events)

      model.buy()
      runCurrent()

      assertEquals(ItemOffer.Buy(Price), model.state.value.offer)
      assertEquals(PurchaseState.Idle, model.state.value.sale.purchase)
      assertTrue(events.isEmpty())
    }

  @Test
  fun buy_pending_saysSoAndStaysOnHoldAfterTheNoticeIsClosed() =
    test {
      repository.purchaseOutcome = BillingPurchaseOutcome.Pending
      val model = loaded()

      model.buy()
      runCurrent()
      assertEquals(PurchaseState.Notice(PurchaseNotice.OnHold), model.state.value.sale.purchase)

      model.dismissNotice()
      runCurrent()

      assertEquals(PurchaseState.Idle, model.state.value.sale.purchase)
      assertEquals(ItemOffer.OnHold, model.state.value.offer)
    }

  @Test
  fun buyAgain_afterAFailure_buysASecondTime() =
    test {
      repository.purchaseOutcome = BillingPurchaseOutcome.Failed(BillingFailure.Network)
      val model = loaded()
      model.buy()
      runCurrent()
      assertEquals(PurchaseState.Notice(PurchaseNotice.Network), model.state.value.sale.purchase)
      repository.purchaseOutcome = BillingPurchaseOutcome.Purchased

      model.buyAgain()
      runCurrent()

      assertEquals(2, repository.bought.size)
      assertEquals(ItemOffer.Owned, model.state.value.offer)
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
      assertEquals(ItemOffer.Buy(Price), model.state.value.offer)
      assertFalse(model.state.value.sale.checkingHold)
    }

  @Test
  fun checkHold_theCardCameThrough_isAMember() =
    test {
      repository.standing.value = Standing(holds = setOf(StoreItem.Card))
      repository.restoreOutcome = FakeMembershipRepository.CardRestored
      val model = loaded()

      model.checkHold()
      runCurrent()

      assertEquals(ItemOffer.Owned, model.state.value.offer)
    }

  @Test
  fun checkHold_withNoHold_asksTheStoreNothing() =
    test {
      val model = loaded()

      model.checkHold()
      runCurrent()

      assertEquals(0, repository.restores)
    }

  @Test
  fun sample_withTapesOnTheShelf_isTheNewestAndItsPicture() =
    test {
      tapes.addVideo(VideoRef.Kept("older"), 1.minutes)
      val newest = tapes.addVideo(VideoRef.Kept("newest"), 2.minutes)

      val sample = loaded().state.value.sample

      assertEquals(newest.id, sample.tape?.id)
      assertFalse(sample.pending)
      assertEquals(listOf(newest.id), pictures.made)
    }

  @Test
  fun sample_onAnEmptyShelf_isTheStandIn() =
    test {
      val sample = loaded().state.value.sample

      assertNull(sample.tape)
      assertFalse(sample.pending)
    }

  @Test
  fun sample_beforeTheShelfIsRead_keepsItsPlace() =
    test {
      assertTrue(
        model()
          .state.value.sample.pending,
      )
    }
}
