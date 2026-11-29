package com.pocketvcr.feature.library.ui.shelf

import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.data.tape.VideosOnOffer
import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.domain.tape.shelf.DefaultTapeRemovals
import com.pocketvcr.core.model.settings.AppSettings
import com.pocketvcr.core.model.tape.RemovedTape
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapeLimits
import com.pocketvcr.core.model.tape.TapeRestoreOutcome
import com.pocketvcr.core.model.tape.shelf.ShelfOrder
import com.pocketvcr.core.model.tape.shelf.ShelfView
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.testing.collected
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

internal class ShelfModelFailedWritesTest : ShelfModelTestBase() {
  private val failure = IllegalStateException("The disk is full")

  private val failingSettings =
    object : SettingsRepository by settings {
      override suspend fun update(block: (AppSettings) -> AppSettings) = throw failure
    }

  private var failRemoves = false
  private var failRestores = false
  private var failDiscards = false

  private val failingTapes =
    object : TapeRepository by repository {
      override suspend fun remove(
        id: TapeId,
        held: (List<VideoRef>) -> Unit,
      ): RemovedTape? = if (failRemoves) throw failure else repository.remove(id, held)

      override suspend fun restore(
        tape: Tape,
        mostOnShelf: Int?,
      ): TapeRestoreOutcome = if (failRestores) throw failure else repository.restore(tape, mostOnShelf)

      override suspend fun discard(tape: Tape) = if (failDiscards) throw failure else repository.discard(tape)
    }

  private fun TestScope.shelf(): ShelfModel =
    model(removals = DefaultTapeRemovals(failingTapes, backgroundScope, VideosOnOffer()))

  @Test
  fun remove_removalFails_saysSoKeepsTheTapeAndCountsNothing() =
    test {
      val tape = repository.addVideo(video, length)
      failRemoves = true
      val model = shelf()
      val events = collected(model.events)

      model.remove(tape.id)
      runCurrent()

      assertEquals(listOf<ShelfModel.Event>(ShelfModel.Event.Failed), events)
      assertEquals(
        listOf(tape.id),
        model.state.value.tapes
          .map { it.id },
      )
      assertTrue(
        model.state.value.removed
          .isEmpty(),
      )
      assertTrue(analytics.events.isEmpty())
    }

  @Test
  fun restore_putBackFails_saysSoOffersTheUndoAgainAndASecondTryPutsItBack() =
    test {
      val tape = repository.addVideo(video, length)
      val model = shelf()
      model.remove(tape.id)
      runCurrent()
      val events = collected(model.events)
      failRestores = true

      model.restore(tape)
      runCurrent()

      assertEquals(listOf<ShelfModel.Event>(ShelfModel.Event.Failed), events)
      assertEquals(
        listOf(tape.id),
        model.state.value.removed
          .map { it.id },
      )
      assertTrue(
        model.state.value.tapes
          .isEmpty(),
      )
      // Pinned again by the screen even though the offer came back before it saw the offer go.
      assertEquals(1, model.state.value.removedAgain)

      failRestores = false
      model.restore(tape)
      runCurrent()

      assertEquals(
        listOf(tape.id),
        model.state.value.tapes
          .map { it.id },
      )
      assertTrue(
        model.state.value.removed
          .isEmpty(),
      )
      assertTrue(repository.discarded.isEmpty())
    }

  @Test
  fun setOrder_cannotBeKept_saysSoKeepsTheOrderAndCountsNothing() =
    test {
      repository.addVideo(video, length)
      val model = model(settings = failingSettings)
      val events = collected(model.events)
      val before = model.state.value.order

      model.setOrder(ShelfOrder.DateShot)
      runCurrent()

      assertEquals(listOf<ShelfModel.Event>(ShelfModel.Event.Failed), events)
      assertEquals(before, model.state.value.order)
      assertTrue(analytics.events.isEmpty())
    }

  @Test
  fun setView_cannotBeKept_saysSoKeepsTheViewAndCountsNothing() =
    test {
      repository.addVideo(video, length)
      val model = model(settings = failingSettings)
      val events = collected(model.events)
      val before = model.state.value.view

      model.setView(ShelfView.Grid)
      runCurrent()

      assertEquals(listOf<ShelfModel.Event>(ShelfModel.Event.Failed), events)
      assertEquals(before, model.state.value.view)
      assertTrue(analytics.events.isEmpty())
    }

  @Test
  fun lapse_whenTheDiscardFails_endsTheOfferAndSaysNothing() =
    test {
      val tape = repository.addVideo(video, length)
      val model = shelf()
      model.remove(tape.id)
      runCurrent()
      val events = collected(model.events)
      failDiscards = true

      advanceTimeBy(TapeLimits.UndoWindow + 1.milliseconds)

      assertTrue(events.isEmpty())
      assertTrue(
        model.state.value.removed
          .isEmpty(),
      )
    }

  @Test
  fun closeOffers_whenTheDiscardFails_endsTheOfferAndSaysNothing() =
    test {
      val tape = repository.addVideo(video, length)
      val model = shelf()
      model.remove(tape.id)
      runCurrent()
      val events = collected(model.events)
      failDiscards = true

      model.closeOffers()
      runCurrent()

      assertTrue(events.isEmpty())
      assertTrue(
        model.state.value.removed
          .isEmpty(),
      )
    }
}
