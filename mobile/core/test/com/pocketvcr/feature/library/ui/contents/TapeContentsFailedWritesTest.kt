package com.pocketvcr.feature.library.ui.contents

import com.pocketvcr.core.data.analytics.FakeAnalytics
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.data.tape.VideosOnOffer
import com.pocketvcr.core.domain.tape.add.DefaultPartRemovals
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.PartRestoreOutcome
import com.pocketvcr.core.model.tape.RemovedPart
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class TapeContentsFailedWritesTest : TapeContentsModelTestBase() {
  private val failure = IllegalStateException("The disk is full")
  private val analytics = FakeAnalytics()

  private var failMoves = false
  private var failTakeOffs = false

  // How many put-backs are written before the next one fails; null for none failing.
  private var restoresBeforeFailing: Int? = null

  private val failingTapes =
    object : TapeRepository by repository {
      override suspend fun moveParts(
        tape: TapeId,
        order: List<PartId>,
      ): List<PartId> = if (failMoves) throw failure else repository.moveParts(tape, order)

      override suspend fun removePart(
        tape: TapeId,
        part: PartId,
        held: (List<VideoRef>) -> Unit,
      ): RemovedPart? = if (failTakeOffs) throw failure else repository.removePart(tape, part, held)

      override suspend fun restorePart(
        removed: RemovedPart,
        mostOnShelf: Int?,
      ): PartRestoreOutcome {
        val left = restoresBeforeFailing
        if (left == 0) throw failure
        if (left != null) restoresBeforeFailing = left - 1
        return repository.restorePart(removed, mostOnShelf)
      }
    }

  private fun TestScope.contents(made: Tape): TapeContentsModel =
    open(
      made,
      tapes = failingTapes,
      removals = DefaultPartRemovals(failingTapes, prepare, backgroundScope, VideosOnOffer()),
      analytics = analytics,
    )

  private fun List<Any>.said() = filterIsInstance<TapeContentsModel.Event>()

  @Test
  fun move_cannotBeWritten_saysSoKeepsTheOrderAndCountsNothing() =
    test {
      val made = shelve(3)
      failMoves = true
      val model = contents(made)
      val events = eventsOf(model)

      model.move(made.parts[2].id, 0)
      runCurrent()

      assertEquals(listOf<TapeContentsModel.Event>(TapeContentsModel.Event.Failed), events.said())
      assertEquals(parts(made), model.order())
      assertNull(model.state.value.offers.moved)
      assertTrue(analytics.events.isEmpty())
    }

  @Test
  fun undoMove_orderCannotBeWritten_saysSoOffersTheUndoAgainAndASecondTryUndoes() =
    test {
      val made = shelve(3)
      val model = contents(made)
      model.move(made.parts[2].id, 0)
      runCurrent()
      val moved = model.order()
      val offer = model.state.value.offers.moved
      val events = eventsOf(model)
      failMoves = true

      model.undoMove()
      runCurrent()

      assertEquals(listOf<TapeContentsModel.Event>(TapeContentsModel.Event.Failed), events.said())
      assertEquals(moved, model.order())
      assertEquals(offer, model.state.value.offers.moved)
      assertEquals(1, model.state.value.offers.again)

      failMoves = false
      model.undoMove()
      runCurrent()

      assertEquals(parts(made), model.order())
      assertNull(model.state.value.offers.moved)
    }

  @Test
  fun takeOff_cannotBeWritten_saysSoKeepsTheVideoAndCountsNothing() =
    test {
      val made = shelve(3)
      failTakeOffs = true
      val model = contents(made)
      val events = eventsOf(model)

      model.takeOff(made.parts[1].id)
      runCurrent()

      assertEquals(listOf<TapeContentsModel.Event>(TapeContentsModel.Event.Failed), events.said())
      assertEquals(parts(made), model.order())
      assertTrue(
        model.state.value.offers.takenOff
          .isEmpty(),
      )
      assertTrue(analytics.events.isEmpty())
    }

  @Test
  fun putBack_writeFailsPartWay_saysSoOffersTheRestAgainAndASecondTryPutsThemBack() =
    test {
      val made = shelve(4)
      val model = contents(made)
      model.takeOff(made.parts[1].id)
      runCurrent()
      model.takeOff(made.parts[2].id)
      runCurrent()
      val events = eventsOf(model)
      // The newest goes back first, and the one after it fails.
      restoresBeforeFailing = 1

      model.putBack()
      runCurrent()

      assertEquals(listOf<TapeContentsModel.Event>(TapeContentsModel.Event.Failed), events.said())
      assertEquals(
        listOf(made.parts[1].id),
        model.state.value.offers.takenOff
          .map { it.part.id },
      )
      assertEquals(listOf(made.parts[0].id, made.parts[2].id, made.parts[3].id), model.order())
      assertEquals(1, model.state.value.offers.again)

      restoresBeforeFailing = null
      model.putBack()
      runCurrent()

      assertEquals(parts(made), model.order())
      assertTrue(
        model.state.value.offers.takenOff
          .isEmpty(),
      )
      assertTrue(repository.discardedParts.isEmpty())
    }
}
