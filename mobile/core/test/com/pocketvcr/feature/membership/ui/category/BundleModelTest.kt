package com.pocketvcr.feature.membership.ui.category

import com.pocketvcr.core.data.analytics.FakeAnalytics
import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.config.FakeSeeStore
import com.pocketvcr.core.domain.review.FakeReviewPrompter
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.analytics.counted
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.store.PackKind
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.feature.membership.domain.PurchaseController
import com.pocketvcr.feature.membership.ui.ItemOffer
import com.pocketvcr.feature.membership.ui.SaleController
import com.pocketvcr.testing.ModelTest
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals

private val Price = DisplayPrice("$9.99")
private val Decks = StoreItem.Bundle(PackKind.Decks)

class BundleModelTest : ModelTest() {
  private val repository = FakeMembershipRepository(prices = FakeMembershipRepository.pricesOf(Decks to Price))
  private val analytics = FakeAnalytics()
  private val seeStore = FakeSeeStore()

  private fun TestScope.opened(kind: PackKind = PackKind.Decks) =
    BundleModel(
      kind,
      repository,
      SaleController(repository, PurchaseController(repository, analytics, FakeReviewPrompter())),
      seeStore,
    ).also {
      runCurrent()
    }

  @Test
  fun state_fromTheStart_isTheKindsBundle() =
    test {
      val model =
        BundleModel(
          PackKind.Decks,
          repository,
          SaleController(repository, PurchaseController(repository, analytics, FakeReviewPrompter())),
          seeStore,
        )

      assertEquals(Decks, model.state.value.bundle)
    }

  @Test
  fun opened_countsTheBundleViewedOnce_andSeesTheStore() =
    test {
      opened()

      assertEquals(
        listOf(AnalyticsEvent.StoreItemViewed(Decks.counted)),
        analytics.events.filterIsInstance<AnalyticsEvent.StoreItemViewed>(),
      )
      assertEquals(1, seeStore.opened)
    }

  @Test
  fun offer_aBundleOnSale_isItsPrice() =
    test {
      assertEquals(ItemOffer.Buy(Price), opened().state.value.offer)
    }
}
