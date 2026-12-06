package com.pocketvcr.feature.membership.ui.store

import com.pocketvcr.core.data.analytics.NoAnalytics
import com.pocketvcr.core.data.config.FakeRemoteConfigRepository
import com.pocketvcr.core.data.config.FakeStoreDisplayRepository
import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.data.settings.FakeSettingsRepository
import com.pocketvcr.core.domain.config.DefaultReadDisplay
import com.pocketvcr.core.domain.config.DefaultSeeStore
import com.pocketvcr.core.domain.membership.RestoreController
import com.pocketvcr.core.domain.store.PricesState
import com.pocketvcr.core.model.config.Placement
import com.pocketvcr.core.model.config.Promo
import com.pocketvcr.core.model.config.PromoId
import com.pocketvcr.core.model.config.RemoteConfig
import com.pocketvcr.core.model.config.StoreDisplay
import com.pocketvcr.core.model.config.StoreDisplayState
import com.pocketvcr.core.model.config.StoreTarget
import com.pocketvcr.core.model.membership.RestoreNotice
import com.pocketvcr.core.model.membership.RestoreOutcome
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.settings.AppSettings
import com.pocketvcr.core.model.settings.DeckStyle
import com.pocketvcr.core.model.store.BillingFailure
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.store.Ownership
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.store.StorePrices
import com.pocketvcr.testing.ModelTest
import com.pocketvcr.testing.SetClock
import com.pocketvcr.testing.collected
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

private val Price = DisplayPrice("$4.99")

class StoreModelTest : ModelTest() {
  private val repository = FakeMembershipRepository(prices = FakeMembershipRepository.cardAt(Price))
  private val settings = FakeSettingsRepository()

  private val remoteConfig = FakeRemoteConfigRepository()
  private val storeDisplay = FakeStoreDisplayRepository()

  private fun model(repository: FakeMembershipRepository = this.repository) =
    StoreModel(
      repository,
      RestoreController(repository, NoAnalytics),
      settings,
      DefaultSeeStore(
        DefaultReadDisplay(remoteConfig, storeDisplay, repository, SetClock(Instant.parse("2026-12-05T12:00:00Z"))),
        storeDisplay,
      ),
    )

  private fun buttonPromo(id: String) =
    RemoteConfig(
      store =
        StoreDisplay(
          promos =
            listOf(
              Promo(PromoId(id), StoreTarget.OfPack(Pack.HorrorSleeves).text, listOf(Placement.ShelfButton.key)),
            ),
        ),
    )

  @Test
  fun opened_aPromoOnTheShelfButton_isSeen() =
    test {
      remoteConfig.config.value = buttonPromo("horror-launch")

      loaded()

      assertEquals(setOf(PromoId("horror-launch")), storeDisplay.state.value?.seen)
    }

  @Test
  fun opened_beforeTheDocumentIsRead_seesItsPromoOnceItIs() =
    test {
      remoteConfig.config.value = null
      loaded()
      assertEquals(emptySet(), storeDisplay.state.value?.seen)

      remoteConfig.config.value = buttonPromo("horror-launch")
      runCurrent()

      assertEquals(setOf(PromoId("horror-launch")), storeDisplay.state.value?.seen)
    }

  @Test
  fun opened_noPromoOnTheShelfButton_seesNothing() =
    test {
      loaded()

      assertEquals(StoreDisplayState(), storeDisplay.state.value)
    }

  private fun TestScope.loaded() = model().also { runCurrent() }

  @Test
  fun state_beforeTheStoreAnswers_isLoading() =
    test {
      assertEquals(PricesState.Loading, model().state.value.prices)
    }

  @Test
  fun state_theCardOnSale_hasItsPrice() =
    test {
      assertEquals(PricesState.Loaded(Price), loaded().state.value.prices)
    }

  @Test
  fun state_theStoreDoesNotAnswer_isUnavailable() =
    test {
      repository.prices = null

      assertEquals(PricesState.Unavailable, loaded().state.value.prices)
    }

  @Test
  fun state_theCardNotOnSale_isLoadedWithNoPrice() =
    test {
      repository.prices = StorePrices()

      assertEquals(PricesState.Loaded(card = null), loaded().state.value.prices)
    }

  @Test
  fun loadPrices_afterTheStoreDidNotAnswer_asksAgain() =
    test {
      repository.prices = null
      val model = loaded()
      repository.prices = FakeMembershipRepository.cardAt(Price)

      model.loadPrices()
      runCurrent()

      assertEquals(PricesState.Loaded(Price), model.state.value.prices)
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

  @Test
  fun membersShelf_whileTheStoreIsOpen_isTaggedWithTheCard() =
    test {
      assertEquals(MembersTag.WithTheCard, loaded().state.value.membersShelf)
    }

  @Test
  fun membersShelf_forAMember_isTaggedYours() =
    test {
      val model = loaded()

      repository.standing.value = Standing(hasCard = true)
      runCurrent()

      assertEquals(MembersTag.Yours, model.state.value.membersShelf)
    }

  @Test
  fun membersShelf_whereTheStoreIsClosed_isHidden() =
    test {
      val closed = FakeMembershipRepository(Standing(hasCard = true), storeOpen = false)

      assertNull(
        model(closed)
          .also { runCurrent() }
          .state.value.membersShelf,
      )
    }
}
