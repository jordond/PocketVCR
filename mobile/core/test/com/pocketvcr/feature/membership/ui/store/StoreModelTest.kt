package com.pocketvcr.feature.membership.ui.store

import com.pocketvcr.core.domain.analytics.NoAnalytics
import com.pocketvcr.core.domain.config.FakeRemoteConfigRepository
import com.pocketvcr.core.domain.config.FakeStoreDisplayRepository
import com.pocketvcr.core.domain.config.Placement
import com.pocketvcr.core.domain.config.Promo
import com.pocketvcr.core.domain.config.PromoId
import com.pocketvcr.core.domain.config.RemoteConfig
import com.pocketvcr.core.domain.config.StoreDisplay
import com.pocketvcr.core.domain.config.StoreDisplayState
import com.pocketvcr.core.domain.config.StoreTarget
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.membership.RestoreFlow
import com.pocketvcr.core.domain.membership.RestoreNotice
import com.pocketvcr.core.domain.membership.RestoreOutcome
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.StorePrices
import com.pocketvcr.core.domain.settings.AppSettings
import com.pocketvcr.core.domain.settings.DeckStyle
import com.pocketvcr.core.domain.settings.FakeSettingsRepository
import com.pocketvcr.core.domain.store.BillingFailure
import com.pocketvcr.core.domain.store.DisplayPrice
import com.pocketvcr.core.domain.store.Ownership
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.feature.config.domain.DefaultReadDisplay
import com.pocketvcr.feature.config.domain.DefaultSeeStore
import com.pocketvcr.feature.membership.ui.MembershipModelTest
import com.pocketvcr.feature.membership.ui.Prices
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

private val Price = DisplayPrice("$4.99")

private object FixedClock : Clock {
  override fun now(): Instant = Instant.parse("2026-12-05T12:00:00Z")
}

@OptIn(ExperimentalCoroutinesApi::class)
class StoreModelTest : MembershipModelTest() {
  private val repository = FakeMembershipRepository(prices = FakeMembershipRepository.cardAt(Price))
  private val settings = FakeSettingsRepository()

  private val remoteConfig = FakeRemoteConfigRepository()
  private val storeDisplay = FakeStoreDisplayRepository()

  private fun model() =
    StoreModel(
      repository,
      RestoreFlow(repository, NoAnalytics),
      settings,
      DefaultSeeStore(DefaultReadDisplay(remoteConfig, storeDisplay, repository, FixedClock), storeDisplay),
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
