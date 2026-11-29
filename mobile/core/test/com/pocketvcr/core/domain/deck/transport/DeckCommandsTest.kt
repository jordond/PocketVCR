package com.pocketvcr.core.domain.deck.transport

import com.pocketvcr.core.model.deck.DeckDirection
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.look.WideTube
import com.pocketvcr.core.model.media.MediaError
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class DeckCommandsTest {
  private fun insert() = DeckCommand.Insert(emptyList(), WideTube, VhsLook(), startAt = 0, done = CompletableDeferred())

  private fun eject() = DeckCommand.Eject(CompletableDeferred())

  @Test
  fun lastWins_noButton_keepsEveryCommand() {
    val commands = listOf(DeckCommand.HoldSearch(held = true), DeckCommand.ReleaseSearch)

    assertEquals(commands, commands.lastWins())
  }

  @Test
  fun lastWins_severalButtons_keepsTheLast() {
    assertEquals(
      listOf<DeckCommand>(DeckCommand.Stop),
      listOf(DeckCommand.Play, DeckCommand.Pause, DeckCommand.Stop).lastWins(),
    )
  }

  @Test
  fun lastWins_aSearchChangeAfterTheLastButton_followsIt() {
    val shuttle = DeckCommand.Shuttle(DeckDirection.Forward)
    val hold = DeckCommand.HoldSearch(held = true)

    val kept =
      listOf(
        DeckCommand.HoldSearch(held = false),
        DeckCommand.Play,
        shuttle,
        hold,
        DeckCommand.ReleaseSearch,
      ).lastWins()

    assertEquals(listOf(shuttle, hold, DeckCommand.ReleaseSearch), kept)
  }

  @Test
  fun lastWins_anInsertThatLoses_isAnsweredBusy() {
    val loser = insert()

    val kept = listOf(loser, DeckCommand.Play).lastWins()

    assertEquals(listOf<DeckCommand>(DeckCommand.Play), kept)
    assertEquals(MediaError.Busy, loser.done.getCompleted())
  }

  @Test
  fun lastWins_anEjectAmongButtons_winsOverAButtonPressedAfterIt() {
    val ejecting = eject()

    assertEquals(listOf<DeckCommand>(ejecting), listOf(DeckCommand.Play, ejecting, DeckCommand.Stop).lastWins())
  }

  @Test
  fun lastWins_severalEjects_keepsTheLastAndAnswersTheOthersWithIt() {
    val first = eject()
    val last = eject()

    val kept = listOf(first, DeckCommand.HoldSearch(held = true), last).lastWins()

    assertEquals(listOf<DeckCommand>(last), kept, "a search change does not follow an eject")
    assertEquals(listOf(first.done), last.alsoDone)
    assertFalse(first.done.isCompleted, "answered when the eject that won is done, not before")
  }
}
