package com.pocketvcr.feature.membership.ui.own

import com.pocketvcr.core.domain.analytics.NoAnalytics
import com.pocketvcr.core.domain.config.FakeSeeStore
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.review.FakeReviewPrompter
import com.pocketvcr.core.domain.store.DisplayPrice
import com.pocketvcr.core.domain.store.Ownership
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.feature.membership.domain.BuyFlow
import com.pocketvcr.feature.membership.ui.MembershipModelTest
import com.pocketvcr.feature.membership.ui.Offer
import com.pocketvcr.feature.membership.ui.SaleModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val Price = DisplayPrice("$14.99")

@OptIn(ExperimentalCoroutinesApi::class)
class OwnStoreModelTest : MembershipModelTest() {
  private val repository =
    FakeMembershipRepository(prices = FakeMembershipRepository.pricesOf(StoreItem.OwnTheStore to Price))

  private val seeStore = FakeSeeStore()

  private fun TestScope.loaded() =
    OwnStoreModel(repository, BuyFlow(repository, NoAnalytics, FakeReviewPrompter()), seeStore).also {
      runCurrent()
    }

  @Test
  fun opened_seesTheStore() =
    test {
      loaded()

      assertEquals(1, seeStore.opened)
    }

  @Test
  fun offer_toAGuest_isItsPrice() =
    test {
      assertEquals(Offer.Buy(Price), loaded().state.value.offer)
    }

  @Test
  fun offer_toAMemberWithPacks_isTheSamePrice() =
    test {
      repository.standing.value = Standing(hasCard = true, ownership = Ownership(packs = setOf(Pack.Combo)))

      assertEquals(Offer.Buy(Price), loaded().state.value.offer)
    }

  @Test
  fun offer_toAnOwner_isOwned() =
    test {
      repository.standing.value = Standing(ownership = Ownership(ownsTheStore = true))

      assertEquals(Offer.Owned, loaded().state.value.offer)
    }

  @Test
  fun buy_purchased_emitsBoughtAndMakesAMember() =
    test {
      val model = loaded()
      val events = collected(model.events)

      model.buy()
      runCurrent()

      assertEquals(listOf<SaleModel.Event>(SaleModel.Event.Bought(StoreItem.OwnTheStore)), events)
      assertTrue(repository.standing.value.isMember)
      assertTrue(Pack.entries.all(repository.standing.value::owns))
    }

  @Test
  fun stocked_isWhatTheStoreLists() =
    test {
      assertEquals(repository.stocked, loaded().stocked)
    }
}
