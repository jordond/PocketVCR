package com.pocketvcr.feature.player.ui

import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.domain.deck.Deck
import com.pocketvcr.core.domain.deck.InsertTape
import com.pocketvcr.core.model.deck.InsertOutcome
import com.pocketvcr.core.model.deck.InsertStep
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.Tape
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val Unreadable = IllegalStateException("The shelf cannot be read")

class PlayerModelFailureTest : PlayerModelTestBase() {
  @Test
  fun insert_whenTheTapeCannotBeRead_leavesAsForAMissingTape() =
    test {
      val id = repository.addVideo(TapeVideo, TapeLength).id
      repository.tapeFailure = Unreadable

      val model = newModel(id)
      runCurrent()

      assertEquals(listOf<PlayerModel.Event>(PlayerModel.Event.Ejected), model.events.value.toList())
      assertFalse(model.state.value.load.failed)
      assertTrue(deck.inserted.isEmpty())
      assertTrue(player.closed)
    }

  @Test
  fun retry_afterTheTapeCouldNotBeRead_isNeverOfferedAndTheCoverDoesNotStay() =
    test {
      val id = repository.addVideo(TapeVideo, TapeLength).id
      repository.tapeFailure = Unreadable
      val model = newModel(id)
      runCurrent()

      model.retry()
      runCurrent()

      assertFalse(model.state.value.load.failed)
      assertTrue(deck.inserted.isEmpty())
      assertEquals(listOf<PlayerModel.Event>(PlayerModel.Event.Ejected), model.events.value.toList())
    }

  @Test
  fun load_whenTheInsertThrows_failsWithTheDialogAndRetryAsksAgain() =
    test {
      val id = repository.addVideo(TapeVideo, TapeLength).id
      repository.setLook(id, VhsLook())
      var asked = 0
      val throwingOnce =
        object : InsertTape {
          override suspend fun invoke(
            tape: Tape,
            deck: Deck,
            startAt: PartId?,
            look: () -> VhsLook,
            holdPlay: Boolean,
            step: (InsertStep) -> Unit,
          ): InsertOutcome {
            asked += 1
            if (asked == 1) throw Unreadable
            return InsertOutcome.Inserted
          }
        }
      val model = newModel(id, insert = throwingOnce)
      runCurrent()
      assertTrue(model.state.value.load.failed)
      assertNull(model.state.value.load.takeover)

      model.retry()
      runCurrent()

      assertEquals(2, asked)
      assertFalse(model.state.value.load.failed)
      assertNull(model.state.value.load.takeover)
    }

  @Test
  fun eject_whenTheDeckThrows_stillClosesAndLeaves() =
    test {
      val failing =
        object : Deck by deck {
          override suspend fun eject() = throw Unreadable
        }
      val id = repository.addVideo(TapeVideo, TapeLength).id
      repository.setLook(id, VhsLook())
      val model = newModel(id, sessionDeck = failing)
      runCurrent()

      model.eject()
      runCurrent()

      assertTrue(player.closed)
      assertEquals(listOf<PlayerModel.Event>(PlayerModel.Event.Ejected), model.events.value.toList())
    }

  @Test
  fun follow_whenALaterReadFails_showsNoDialogAndTheTapePlaysOn() =
    test {
      val model = model()
      become(Transport.Playing)
      repository.tapeFailure = Unreadable

      repository.rename(stored.id, "Summer")
      runCurrent()

      assertFalse(model.state.value.load.failed)
      assertEquals(Transport.Playing, model.state.value.deck.transport)
      assertTrue(model.events.value.isEmpty())
    }
}
