package com.pocketvcr.feature.settings.ui.deckstyle

import com.pocketvcr.core.data.analytics.NoAnalytics
import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.data.settings.FakeSettingsRepository
import com.pocketvcr.core.domain.membership.GateRequests
import com.pocketvcr.core.model.membership.Gate
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.settings.AppSettings
import com.pocketvcr.core.model.settings.DeckStyle
import com.pocketvcr.core.model.settings.SoundSet
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.store.Ownership
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.platform.sound.FakeSoundEffects
import com.pocketvcr.core.platform.sound.SoundCall
import com.pocketvcr.core.platform.sound.SoundDemo
import com.pocketvcr.testing.ModelTest
import com.pocketvcr.testing.collected
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DeckStyleModelTest : ModelTest() {
  private var settings = FakeSettingsRepository()
  private var membership = FakeMembershipRepository()

  private val sounds = FakeSoundEffects()
  private val gates = GateRequests()

  private fun TestScope.model() = DeckStyleModel(settings, membership, sounds, NoAnalytics, gates).also { runCurrent() }

  @Test
  fun decks_toAGuest_areTheRentalAndTheSoldOnesWithTheirPrices() =
    test {
      membership.prices = FakeMembershipRepository.pricesOf(StoreItem.OfPack(Pack.Combo) to DisplayPrice("$1.99"))

      val decks = model().state.value.decks

      assertEquals(DeckStyle.entries.toList(), decks.map { it.value })
      assertEquals(listOf(true, false, false, false, false, false), decks.map { it.usable })
      assertEquals(listOf(DeckStyle.GoldCard), decks.filter { it.membersOnly }.map { it.value })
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
      val events = collected(model.events)

      model.hear(DeckStyleModel.SoundOption(SoundSet.Combo, usable = false))
      runCurrent()

      assertEquals(
        listOf<SoundCall>(SoundCall.Heard(SoundSet.Combo, listOf(SoundDemo.TapeIn, SoundDemo.Play))),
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

      model.hear(DeckStyleModel.SoundOption(set = null))
      runCurrent()

      assertEquals(
        SoundCall.Heard(SoundSet.Rental, listOf(SoundDemo.TapeIn, SoundDemo.Play)),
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
      val events = collected(model.events)

      model.setDeck(DeckStyle.Camcorder)
      runCurrent()

      assertEquals(listOf<DeckStyleModel.Event>(DeckStyleModel.Event.OpenPack(Pack.Camcorder)), events)
      assertEquals(DeckStyle.Rental, settings.settings.value.deckStyle)
    }

  @Test
  fun setDeck_theGoldCard_asAGuest_opensTheMembersGateAndKeepsTheDeck() =
    test {
      val model = model()
      val events = collected(model.events)
      val asked = collected(gates.requests.map { listOf(it.gate) })

      model.setDeck(DeckStyle.GoldCard)
      runCurrent()

      assertEquals(listOf(Gate.MembersPack), asked)
      assertTrue(events.isEmpty())
      assertEquals(DeckStyle.Rental, settings.settings.value.deckStyle)
    }

  @Test
  fun setDeck_theGoldCard_asAMember_storesIt() =
    test {
      membership.standing.value = Standing(hasCard = true)
      val model = model()
      val asked = collected(gates.requests.map { listOf(it.gate) })

      assertTrue(
        model.state.value.decks
          .single { it.value == DeckStyle.GoldCard }
          .usable,
      )
      model.setDeck(DeckStyle.GoldCard)
      runCurrent()

      assertEquals(DeckStyle.GoldCard, settings.settings.value.deckStyle)
      assertTrue(asked.isEmpty())
    }

  @Test
  fun decks_whereTheStoreIsClosed_leaveOutTheGoldCardForAGuest() =
    test {
      membership = FakeMembershipRepository(storeOpen = false)

      assertTrue(
        model()
          .state.value.decks
          .none { it.value == DeckStyle.GoldCard },
      )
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
      val events = collected(model.events)

      model.setSounds(SoundSet.EditBay)
      runCurrent()

      assertEquals(listOf<DeckStyleModel.Event>(DeckStyleModel.Event.OpenPack(Pack.EditBaySounds)), events)
      assertEquals(null, settings.settings.value.soundSet)
    }
}
