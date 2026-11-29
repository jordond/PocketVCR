package com.pocketvcr.feature.membership.ui.own

import com.pocketvcr.core.data.analytics.NoAnalytics
import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.config.FakeSeeStore
import com.pocketvcr.core.domain.review.FakeReviewPrompter
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.store.Ownership
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.feature.membership.domain.PurchaseController
import com.pocketvcr.feature.membership.ui.ItemOffer
import com.pocketvcr.feature.membership.ui.SaleController
import com.pocketvcr.testing.ModelTest
import com.pocketvcr.testing.collected
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val Price = DisplayPrice("$14.99")

class OwnStoreModelTest : ModelTest() {
  private val repository =
    FakeMembershipRepository(prices = FakeMembershipRepository.pricesOf(StoreItem.OwnTheStore to Price))

  private val seeStore = FakeSeeStore()

  private fun TestScope.loaded() =
    OwnStoreModel(
      repository,
      SaleController(repository, PurchaseController(repository, NoAnalytics, FakeReviewPrompter())),
      seeStore,
    ).also {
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
      assertEquals(ItemOffer.Buy(Price), loaded().state.value.offer)
    }

  @Test
  fun offer_toAMemberWithPacks_isTheSamePrice() =
    test {
      repository.standing.value = Standing(hasCard = true, ownership = Ownership(packs = setOf(Pack.Combo)))

      assertEquals(ItemOffer.Buy(Price), loaded().state.value.offer)
    }

  @Test
  fun offer_toAnOwner_isOwned() =
    test {
      repository.standing.value = Standing(ownership = Ownership(ownsTheStore = true))

      assertEquals(ItemOffer.Owned, loaded().state.value.offer)
    }

  @Test
  fun buy_purchased_emitsBoughtAndMakesAMember() =
    test {
      val model = loaded()
      val events = collected(model.events)

      model.buy()
      runCurrent()

      assertEquals(listOf<OwnStoreModel.Event>(OwnStoreModel.Event.Bought), events)
      assertTrue(repository.standing.value.isMember)
      assertTrue(Pack.entries.all(repository.standing.value::owns))
    }

  @Test
  fun stocked_isWhatTheStoreLists() =
    test {
      assertEquals(repository.stocked, loaded().state.value.stocked)
    }
}
