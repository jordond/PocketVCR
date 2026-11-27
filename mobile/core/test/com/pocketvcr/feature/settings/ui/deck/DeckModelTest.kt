package com.pocketvcr.feature.settings.ui.deck

import com.pocketvcr.core.domain.analytics.NoAnalytics
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.settings.AppSettings
import com.pocketvcr.core.domain.settings.DeckStyle
import com.pocketvcr.core.domain.settings.FakeSettingsRepository
import com.pocketvcr.core.domain.settings.SoundSet
import com.pocketvcr.core.domain.store.DisplayPrice
import com.pocketvcr.core.domain.store.Ownership
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.core.platform.sound.FakeSoundEffects
import com.pocketvcr.core.platform.sound.SoundCall
import com.pocketvcr.core.platform.sound.SoundSample
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DeckModelTest {
  private val dispatcher = StandardTestDispatcher()
  private var settings = FakeSettingsRepository()
  private var membership = FakeMembershipRepository()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  private fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

  private val sounds = FakeSoundEffects()

  private fun TestScope.model() = DeckModel(settings, membership, sounds, NoAnalytics).also { runCurrent() }

  private fun TestScope.eventsOf(model: DeckModel): List<DeckModel.Event> {
    val events = mutableListOf<DeckModel.Event>()
    backgroundScope.launch { model.events.collect { events += it } }
    return events
  }

  @Test
  fun decks_toAGuest_areTheRentalAndTheSoldOnesWithTheirPrices() =
    test {
      membership.prices = FakeMembershipRepository.pricesOf(StoreItem.OfPack(Pack.Combo) to DisplayPrice("$1.99"))

      val decks = model().state.value.decks

      assertEquals(DeckStyle.entries.toList(), decks.map { it.value })
      assertEquals(listOf(true, false, false, false, false), decks.map { it.usable })
      assertEquals(DisplayPrice("$1.99"), decks.first { it.value == DeckStyle.Combo }.price)
    }

  @Test
  fun decks_whereNothingIsSold_areOnlyWhatIsOwned() =
    test {
      membership =
        FakeMembershipRepository(Standing(ownership = Ownership(packs = setOf(Pack.EditBay))), storeOpen = false)

      assertEquals(
        listOf(DeckStyle.Rental, DeckStyle.EditBay),
        model()
          .state.value.decks
          .map { it.value },
      )
      assertEquals(0, membership.priceRequests)
    }

  @Test
  fun hear_aSetNotOwned_playsItWithoutChoosingItOrOpeningTheStore() =
    test {
      val model = model()
      val events = eventsOf(model)

      model.hear(DeckModel.SoundOption(SoundSet.Combo, usable = false))
      runCurrent()

      assertEquals(
        listOf<SoundCall>(SoundCall.Heard(SoundSet.Combo, listOf(SoundSample.TapeIn, SoundSample.Play))),
        sounds.calls,
      )
      assertEquals(null, settings.settings.value.soundSet)
      assertTrue(events.isEmpty())
    }

  @Test
  fun hear_matchTheDeck_playsTheSetTheDeckWouldPlay() =
    test {
      settings = FakeSettingsRepository(AppSettings(deckStyle = DeckStyle.Combo))
      val model = model()

      model.hear(DeckModel.SoundOption(set = null))
      runCurrent()

      assertEquals(
        SoundCall.Heard(SoundSet.Rental, listOf(SoundSample.TapeIn, SoundSample.Play)),
        sounds.calls.single(),
      )
    }

  @Test
  fun setDeck_owned_storesIt() =
    test {
      membership.standing.value = Standing(ownership = Ownership(packs = setOf(Pack.RecRoom)))
      val model = model()

      model.setDeck(DeckStyle.RecRoom)
      runCurrent()

      assertEquals(DeckStyle.RecRoom, settings.settings.value.deckStyle)
      assertEquals(DeckStyle.RecRoom, model.state.value.deck)
    }

  @Test
  fun setDeck_notOwned_opensItsPackAndKeepsTheDeck() =
    test {
      val model = model()
      val events = eventsOf(model)

      model.setDeck(DeckStyle.Camcorder)
      runCurrent()

      assertEquals(listOf<DeckModel.Event>(DeckModel.Event.OpenPack(Pack.Camcorder)), events)
      assertEquals(DeckStyle.Rental, settings.settings.value.deckStyle)
    }

  @Test
  fun decks_afterARefund_keepTheDeckInUseUntilAnotherIsPicked() =
    test {
      settings = FakeSettingsRepository(AppSettings(deckStyle = DeckStyle.Combo))
      val model = model()

      assertTrue(
        model.state.value.decks
          .first { it.value == DeckStyle.Combo }
          .usable,
      )

      model.setDeck(DeckStyle.Rental)
      runCurrent()

      assertFalse(
        model.state.value.decks
          .first { it.value == DeckStyle.Combo }
          .usable,
      )
    }

  @Test
  fun soundOptions_toAGuest_areMatchTheDeckTheRentalsAndTheSoldOnes() =
    test {
      val options = model().state.value.soundOptions

      assertEquals(listOf(null) + SoundSet.entries, options.map { it.set })
      assertEquals(listOf(true, true, false, false, false, false), options.map { it.usable })
      assertEquals(
        null,
        model()
          .state.value.soundOption
          ?.set,
      )
    }

  @Test
  fun soundOptions_leaveOutASetWhosePackIsNotListed() =
    test {
      membership = FakeMembershipRepository(stocked = Pack.entries.toSet() - Pack.TopLoaderSounds)

      assertFalse(
        model()
          .state.value.soundOptions
          .any { it.set == SoundSet.TopLoader },
      )
    }

  @Test
  fun setSounds_owned_storesItAndMatchingTheDeckClearsIt() =
    test {
      membership.standing.value = Standing(ownership = Ownership(packs = setOf(Pack.CamcorderSounds)))
      val model = model()

      model.setSounds(SoundSet.Camcorder)
      runCurrent()
      assertEquals(SoundSet.Camcorder, settings.settings.value.soundSet)

      model.setSounds(null)
      runCurrent()
      assertEquals(null, settings.settings.value.soundSet)
    }

  @Test
  fun setSounds_notOwned_opensItsPack() =
    test {
      val model = model()
      val events = eventsOf(model)

      model.setSounds(SoundSet.EditBay)
      runCurrent()

      assertEquals(listOf<DeckModel.Event>(DeckModel.Event.OpenPack(Pack.EditBaySounds)), events)
      assertEquals(null, settings.settings.value.soundSet)
    }
}
