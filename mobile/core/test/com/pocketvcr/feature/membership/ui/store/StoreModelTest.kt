package com.pocketvcr.feature.membership.ui.store

import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.membership.RestoreFlow
import com.pocketvcr.core.domain.membership.RestoreNotice
import com.pocketvcr.core.domain.membership.RestoreOutcome
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.StorePrices
import com.pocketvcr.core.domain.settings.AppSettings
import com.pocketvcr.core.domain.settings.DeckStyle
import com.pocketvcr.core.domain.settings.FakeSettingsRepository
import com.pocketvcr.core.domain.store.Ownership
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.core.platform.billing.BillingFailure
import com.pocketvcr.core.platform.billing.DisplayPrice
import com.pocketvcr.feature.membership.ui.MembershipModelTest
import com.pocketvcr.feature.membership.ui.Prices
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val Price = DisplayPrice("$4.99")

@OptIn(ExperimentalCoroutinesApi::class)
class StoreModelTest : MembershipModelTest() {
  private val repository = FakeMembershipRepository(prices = FakeMembershipRepository.cardAt(Price))
  private val settings = FakeSettingsRepository()

  private fun model() = StoreModel(repository, RestoreFlow(repository), settings)

  private fun TestScope.loaded() = model().also { runCurrent() }

  @Test
  fun state_beforeTheStoreAnswers_isLoading() =
    test {
      assertEquals(Prices.Loading, model().state.value.prices)
    }

  @Test
  fun state_theCardOnSale_hasItsPrice() =
    test {
      assertEquals(Prices.Loaded(Price), loaded().state.value.prices)
    }

  @Test
  fun state_theStoreDoesNotAnswer_isUnavailable() =
    test {
      repository.prices = null

      assertEquals(Prices.Unavailable, loaded().state.value.prices)
    }

  @Test
  fun state_theCardNotOnSale_isLoadedWithNoPrice() =
    test {
      repository.prices = StorePrices()

      assertEquals(Prices.Loaded(card = null), loaded().state.value.prices)
    }

  @Test
  fun loadPrices_afterTheStoreDidNotAnswer_asksAgain() =
    test {
      repository.prices = null
      val model = loaded()
      repository.prices = FakeMembershipRepository.cardAt(Price)

      model.loadPrices()
      runCurrent()

      assertEquals(Prices.Loaded(Price), model.state.value.prices)
      assertEquals(2, repository.priceRequests)
    }

  @Test
  fun state_aMember_followsTheStanding() =
    test {
      val model = loaded()

      repository.standing.value = Standing(hasCard = true)
      runCurrent()

      assertTrue(model.state.value.standing.isMember)
    }

  @Test
  fun state_anOrderOnHold_followsTheStanding() =
    test {
      val model = loaded()

      repository.standing.value = Standing(holds = setOf(StoreItem.Card))
      runCurrent()

      assertTrue(model.state.value.standing.pending)
    }

  @Test
  fun state_whenOpened_doesNotAskTheStoreToRestore() =
    test {
      loaded()

      assertEquals(0, repository.restores)
    }

  @Test
  fun restore_restored_emitsRestoredAndShowsNoNotice() =
    test {
      repository.restoreOutcome = FakeMembershipRepository.CardRestored
      val model = loaded()
      val events = collected(model.events)

      model.restore()
      runCurrent()

      assertEquals(listOf<StoreModel.Event>(StoreModel.Event.Restored), events)
      assertNull(model.state.value.restore.notice)
    }

  @Test
  fun restore_nothingToRestore_showsTheNotice() =
    test {
      val model = loaded()
      val events = collected(model.events)

      model.restore()
      runCurrent()

      assertEquals(RestoreNotice.NothingToRestore, model.state.value.restore.notice)
      assertTrue(events.isEmpty())
    }

  @Test
  fun restore_failed_showsWhy() =
    test {
      repository.restoreOutcome = RestoreOutcome.Failed(BillingFailure.Store)
      val model = loaded()

      model.restore()
      runCurrent()

      assertEquals(RestoreNotice.Failed(BillingFailure.Store), model.state.value.restore.notice)
    }

  @Test
  fun dismissRestoreNotice_afterANotice_clearsIt() =
    test {
      val model = loaded()
      model.restore()
      runCurrent()

      model.dismissRestoreNotice()
      runCurrent()

      assertNull(model.state.value.restore.notice)
    }

  @Test
  fun state_stocked_isWhatTheStoreLists() =
    test {
      assertEquals(repository.stocked, model().state.value.stocked)
    }

  @Test
  fun state_inUse_isTheDeckThatIsChosenAndTheSoundsItPlays() =
    test {
      val model = model()
      assertEquals(setOf(Pack.Rental, Pack.RentalSounds), model.state.value.inUse)

      settings.settings.value = AppSettings(deckStyle = DeckStyle.EditBay)
      repository.standing.value = Standing(ownership = Ownership(packs = setOf(Pack.EditBaySounds)))
      runCurrent()

      assertEquals(setOf(Pack.EditBay, Pack.EditBaySounds), model.state.value.inUse)
    }
}
