package app.bekindrewind.feature.deck.ui

import app.bekindrewind.core.domain.deck.DeckButton
import app.bekindrewind.core.domain.deck.Transport
import app.bekindrewind.core.domain.export.ExportState
import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.tape.TapeId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerModelTapeTest : PlayerModelTestBase() {
  @Test
  fun insert_newTape_takesTheSettingsDefaultsAndSavesThem() =
    test {
      settings.update { it.copy(tvGlass = false) }
      val model = model(look = null)

      val look = model.state.value.look
      assertEquals(settings.settings.value.defaultLook(seed = look.seed), look)
      assertEquals(look, stored.look)
      assertEquals(look, deck.look)
    }

  @Test
  fun insert_tapeWithALook_usesItOverTheSettings() =
    test {
      val own = VhsLook(wear = 0.8f, seed = 7)
      val model = model(own)

      assertEquals(own, model.state.value.look)
      assertEquals(own, deck.look)
    }

  @Test
  fun changeLook_isSavedToTheTape() =
    test {
      val model = model()

      model.setWear(0.9f)
      assertNotEquals(0.9f, stored.look?.wear)
      advanceTimeBy(PlayerModel.SaveDelay + Tick)
      runCurrent()

      assertEquals(model.state.value.look, stored.look)
      assertEquals(0.9f, stored.look?.wear)
    }

  @Test
  fun eject_withAnUnsavedLook_savesItFirst() =
    test {
      val model = model()

      model.setWear(0.9f)
      model.eject()
      runCurrent()

      assertEquals(0.9f, stored.look?.wear)
    }

  @Test
  fun play_marksTheTapePlayed_once() =
    test {
      val model = model()
      assertNull(stored.lastPlayedAt)

      become(Transport.Playing)
      assertNotNull(stored.lastPlayedAt)
      repository.now = repository.now + 1.minutes
      become(Transport.Paused)
      become(Transport.Playing)

      assertEquals(Instant.fromEpochMilliseconds(1_700_000_000_000), stored.lastPlayedAt)
      model.eject()
    }

  @Test
  fun eject_atCounterZero_marksTheTapeRewound() =
    test {
      val model = model()
      become(Transport.Playing)

      model.eject()
      runCurrent()

      assertTrue(stored.ejectedRewound)
    }

  @Test
  fun eject_midTape_marksItNotRewound() =
    test {
      val model = model()
      become(Transport.Playing)
      deck.update { it.copy(counter = 90.seconds) }
      runCurrent()

      model.eject()
      runCurrent()

      assertFalse(stored.ejectedRewound)
    }

  @Test
  fun insert_tapeThatIsGone_leavesThePlayer() =
    test {
      val model = newModel()

      model.insert(TapeId("gone"))
      runCurrent()

      assertEquals(listOf<PlayerModel.Event>(PlayerModel.Event.Ejected), model.events.value.toList())
      assertTrue(deck.inserted.isEmpty())
    }

  @Test
  fun insert_newTape_takesItsSeedFromTheSource() =
    test {
      seed = 4242

      val model = model(look = null)

      assertEquals(4242, model.state.value.look.seed)
      assertEquals(4242, stored.look?.seed)
    }

  @Test
  fun rename_whilePlaying_pausesTheDeckAndOpensTheLabelMaker() =
    test {
      val model = model()
      become(Transport.Playing)

      model.rename()
      runCurrent()

      assertEquals(listOf(DeckButton.Pause), pressed)
      assertEquals(
        listOf<PlayerModel.Event>(PlayerModel.Event.OpenLabelMaker(stored.id)),
        model.events.value.toList(),
      )
    }

  @Test
  fun export_whileSearching_pausesTheDeck() =
    test {
      val model = model()
      become(Transport.Cue)

      model.export()
      runCurrent()

      assertEquals(listOf(DeckButton.Pause), pressed)
      assertEquals(
        listOf<PlayerModel.Event>(PlayerModel.Event.OpenExport(stored.id)),
        model.events.value.toList(),
      )
    }

  @Test
  fun export_whileStopped_leavesTheDeckAlone() =
    test {
      val model = model()

      model.export()
      runCurrent()

      assertTrue(pressed.isEmpty())
    }

  @Test
  fun export_withAnUnsavedLook_savesItBeforeOpeningTheExport() =
    test {
      val model = model()
      model.setWear(0.9f)
      assertNotEquals(0.9f, stored.look?.wear)

      model.export()
      assertTrue(
        model.events.value
          .toList()
          .isEmpty(),
      )
      runCurrent()

      assertEquals(0.9f, stored.look?.wear)
      assertEquals(
        listOf<PlayerModel.Event>(PlayerModel.Event.OpenExport(stored.id)),
        model.events.value.toList(),
      )
    }

  @Test
  fun exportProgress_ofAnotherTape_opensThatTapesExport() =
    test {
      val model = model()
      val other = TapeId("other")
      exports.current.value = ExportState.Running(other, fraction = 0.3f, remaining = null)
      runCurrent()

      model.exportProgress()
      runCurrent()

      assertEquals(
        0.3f,
        model.state.value.export
          ?.fraction,
      )
      assertEquals(
        listOf<PlayerModel.Event>(PlayerModel.Event.OpenExport(other)),
        model.events.value.toList(),
      )
    }
}
