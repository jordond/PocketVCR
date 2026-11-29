package com.pocketvcr.feature.player.ui

import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.model.deck.DeckButton
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.navigation.PlayerEntry
import com.pocketvcr.ui.hardware.deck.TransportButton
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * A tape that opens on the rewind logo, as on web: it holds at its start until the logo has played.
 */
class PlayerModelIdentTest : PlayerModelTestBase() {
  private suspend fun TestScope.logoModel(entry: PlayerEntry = PlayerEntry.FromShelf): PlayerModel {
    val id = repository.addVideo(TapeVideo, TapeLength).id
    repository.setLook(id, VhsLook())
    return newModel(id, entry, opensOnLogo = true).also {
      runCurrent()
    }
  }

  private fun TestScope.wait(length: Duration) {
    advanceTimeBy(length + 1.milliseconds)
    runCurrent()
  }

  @Test
  fun insert_whereATapeOpensOnTheLogo_holdsPlayAndStartsTheLogosClock() =
    test {
      val model = logoModel()

      assertTrue(deck.heldPlay)
      assertEquals(TapeIdent.Logo, model.state.value.load.ident)
      assertNotNull(model.state.value.load.identStartedAt)
      assertTrue(pressed.isEmpty())
    }

  @Test
  fun theLogo_oncePlayed_playsTheTapeUnderTheCutAndThenClears() =
    test {
      val model = logoModel()

      wait(IdentLength)
      assertEquals(TapeIdent.Cut, model.state.value.load.ident)
      assertEquals(listOf(DeckButton.Play), pressed)

      wait(CutLength)
      assertEquals(TapeIdent.None, model.state.value.load.ident)
      assertNull(model.state.value.load.identStartedAt)
      assertEquals(listOf(DeckButton.Play), pressed)
    }

  @Test
  fun press_duringTheLogo_endsItAndDoesWhatTheKeyDoes() =
    test {
      val model = logoModel()

      model.press(TransportButton.PlayPause)
      runCurrent()
      wait(IdentLength)

      assertEquals(TapeIdent.None, model.state.value.load.ident)
      assertEquals(listOf(DeckButton.Play), pressed)
    }

  @Test
  fun fullscreen_duringTheLogo_endsItWithTheTapeHeld() =
    test {
      val model = logoModel()

      model.fullscreen(true)
      runCurrent()
      wait(IdentLength)

      assertEquals(TapeIdent.None, model.state.value.load.ident)
      assertTrue(pressed.isEmpty())
    }

  @Test
  fun theDeckMoving_duringTheLogo_endsItAndPlaysNothing() =
    test {
      val model = logoModel()

      become(Transport.FastForward)
      wait(IdentLength)

      assertEquals(TapeIdent.None, model.state.value.load.ident)
      assertTrue(pressed.isEmpty())
    }

  @Test
  fun eject_duringTheLogo_playsNothing() =
    test {
      val model = logoModel()

      model.eject()
      runCurrent()
      wait(IdentLength)

      assertFalse(DeckButton.Play in pressed)
    }

  @Test
  fun skipIdent_playsTheTapeAtOnce() =
    test {
      val model = logoModel()

      model.skipIdent()
      runCurrent()

      assertEquals(TapeIdent.Cut, model.state.value.load.ident)
      assertEquals(listOf(DeckButton.Play), pressed)
    }

  @Test
  fun insert_atAVideo_opensWithoutTheLogo() =
    test {
      val model = logoModel(PlayerEntry.AtPart(PartId("any")))

      assertFalse(deck.heldPlay)
      assertEquals(TapeIdent.None, model.state.value.load.ident)
    }

  @Test
  fun insert_withAutoPlayOff_opensWithoutTheLogo() =
    test {
      settings.update { it.copy(autoPlay = false) }
      val model = logoModel()

      assertFalse(deck.heldPlay)
      assertEquals(TapeIdent.None, model.state.value.load.ident)
    }

  @Test
  fun insert_whereATapeDoesNotOpenOnTheLogo_doesNotHoldPlay() =
    test {
      val model = model()

      assertFalse(deck.heldPlay)
      assertEquals(TapeIdent.None, model.state.value.load.ident)
    }
}
