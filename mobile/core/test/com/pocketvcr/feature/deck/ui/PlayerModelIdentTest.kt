package com.pocketvcr.feature.deck.ui

import com.pocketvcr.core.domain.deck.DeckButton
import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.ui.components.TransportButton
import com.pocketvcr.ui.navigation.PlayerEntry
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

/** A tape that opens on the rewind logo, as on web: it holds at its start until the logo has played. */
@OptIn(ExperimentalCoroutinesApi::class)
class PlayerModelIdentTest : PlayerModelTestBase() {
  private suspend fun TestScope.logoModel(entry: PlayerEntry = PlayerEntry.FromShelf): PlayerModel {
    val id = repository.addVideo(Video, TapeLength).id
    repository.setLook(id, VhsLook())
    return newModel(opensOnLogo = true).also {
      it.insert(id, entry)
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
      assertEquals(TapeIdent.Logo, model.state.value.ident)
      assertNotNull(model.state.value.identStartedAt)
      assertTrue(pressed.isEmpty())
    }

  @Test
  fun theLogo_oncePlayed_playsTheTapeUnderTheCutAndThenClears() =
    test {
      val model = logoModel()

      wait(IdentLength)
      assertEquals(TapeIdent.Cut, model.state.value.ident)
      assertEquals(listOf(DeckButton.Play), pressed)

      wait(CutLength)
      assertEquals(TapeIdent.None, model.state.value.ident)
      assertNull(model.state.value.identStartedAt)
      assertEquals(listOf(DeckButton.Play), pressed)
    }

  @Test
  fun press_duringTheLogo_endsItAndDoesWhatTheKeyDoes() =
    test {
      val model = logoModel()

      model.press(TransportButton.PlayPause)
      runCurrent()
      wait(IdentLength)

      assertEquals(TapeIdent.None, model.state.value.ident)
      assertEquals(listOf(DeckButton.Play), pressed)
    }

  @Test
  fun fullscreen_duringTheLogo_endsItWithTheTapeHeld() =
    test {
      val model = logoModel()

      model.fullscreen(true)
      runCurrent()
      wait(IdentLength)

      assertEquals(TapeIdent.None, model.state.value.ident)
      assertTrue(pressed.isEmpty())
    }

  @Test
  fun theDeckMoving_duringTheLogo_endsItAndPlaysNothing() =
    test {
      val model = logoModel()

      become(Transport.FastForward)
      wait(IdentLength)

      assertEquals(TapeIdent.None, model.state.value.ident)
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

      assertEquals(TapeIdent.Cut, model.state.value.ident)
      assertEquals(listOf(DeckButton.Play), pressed)
    }

  @Test
  fun insert_atAVideo_opensWithoutTheLogo() =
    test {
      val model = logoModel(PlayerEntry.AtPart(PartId("any")))

      assertFalse(deck.heldPlay)
      assertEquals(TapeIdent.None, model.state.value.ident)
    }

  @Test
  fun insert_withAutoPlayOff_opensWithoutTheLogo() =
    test {
      settings.update { it.copy(autoPlay = false) }
      val model = logoModel()

      assertFalse(deck.heldPlay)
      assertEquals(TapeIdent.None, model.state.value.ident)
    }

  @Test
  fun insert_whereATapeDoesNotOpenOnTheLogo_doesNotHoldPlay() =
    test {
      val model = model()

      assertFalse(deck.heldPlay)
      assertEquals(TapeIdent.None, model.state.value.ident)
    }
}
