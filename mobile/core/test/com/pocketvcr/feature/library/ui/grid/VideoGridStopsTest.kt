package com.pocketvcr.feature.library.ui.grid

import com.pocketvcr.core.domain.tape.ShelfNotice
import com.pocketvcr.feature.library.ui.grid.VideoGridModel.Event
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A taping the system stopped, one a video the tape had failed in, and one that ends with nobody watching. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class VideoGridStopsTest : VideoGridTestBase() {
  @Test
  fun taping_theSystemStopsTheCopiesOfANewTape_shelvesItWithoutPlayingItAndClearsThePicks() =
    test {
      val model = model()
      val events = eventsOf(model)
      model.startSelecting()
      pick(model, 1, 2)
      model.confirm()
      runCurrent()
      val tape = prepare.tape!!

      prepare.stop()
      runCurrent()

      assertEquals(listOf<Event>(Event.Shelved(tape)), events)
      assertEquals(emptyList(), model.state.value.picked)
      assertNull(model.state.value.taping)
      assertEquals(listOf(tape), repository.current.map { it.id })
    }

  @Test
  fun cancelTaping_afterTheBatchWasStoppedAndBeforeTheCardHeardOfIt_saysShelvedAndNotCancelled() =
    test {
      val model = model()
      val events = eventsOf(model)
      model.startSelecting()
      pick(model, 1, 2)
      model.confirm()
      runCurrent()
      val tape = prepare.tape!!
      prepare.stop()

      model.cancelTaping()
      runCurrent()

      assertEquals(listOf<Event>(Event.Shelved(tape)), events)
      assertEquals(listOf(tape), repository.current.map { it.id })
    }

  @Test
  fun taping_theSystemStopsAnAddToATape_leavesTheGridWithTheVideosOnTheTape() =
    test {
      val tape = tapeOfVideos(0, 3)
      val model = model()
      model.addTo(tape.id)
      runCurrent()
      val events = eventsOf(model)
      pick(model, 5, 6)
      model.confirm()
      runCurrent()

      prepare.stop()
      runCurrent()

      assertEquals(listOf<Event>(Event.Leave), events)
      assertEquals(emptyList(), model.state.value.picked)
      assertEquals(
        4,
        repository.current
          .single()
          .parts.size,
      )
    }

  @Test
  fun taping_aVideoTheTapeHadFailsAndTheAddedOnesAreMadeReady_endsAsTapedAndDoesNotSayAllFailed() =
    test {
      val tape = tapeOfVideos(0, 3)
      val model = model()
      model.addTo(tape.id)
      runCurrent()
      val events = eventsOf(model)
      pick(model, 5, 6)
      model.confirm()
      runCurrent()
      val held = tape.parts.map { it.id }
      val added = prepare.partsOf() - held.toSet()
      assertEquals(2, added.size)

      prepare.finish(ready = added + held.drop(1), failed = held.take(1))
      runCurrent()

      assertEquals(listOf<Event>(Event.Leave), events)
      assertNull(model.state.value.taping)
      assertEquals(
        4,
        repository.current
          .single()
          .parts.size,
      )
    }

  @Test
  fun keepBrowsing_thenEveryCopyOfTheNewTapeFails_leavesTheShelfTheWord() =
    test {
      val model = model()
      val events = eventsOf(model)
      model.startSelecting()
      pick(model, 1, 2)
      model.confirm()
      runCurrent()

      model.keepBrowsing()
      prepare.finish(ready = emptyList(), failed = prepare.partsOf())
      runCurrent()

      assertEquals(listOf(ShelfNotice.NoneCouldBePlayed), notices.posted)
      assertEquals(emptyList(), events)
    }

  @Test
  fun keepBrowsing_thenSomeCopiesOfTheNewTapeAreMade_saysNothing() =
    test {
      val model = model()
      model.startSelecting()
      pick(model, 1, 2)
      model.confirm()
      runCurrent()
      val parts = prepare.partsOf()

      model.keepBrowsing()
      prepare.finish(ready = parts.take(1), failed = parts.drop(1))
      runCurrent()

      assertTrue(notices.posted.isEmpty())
    }

  @Test
  fun taping_everyVideoFailedWithTheCardShown_saysSoOnTheGridAndLeavesTheShelfNoWord() =
    test {
      val model = model()
      val events = eventsOf(model)
      model.startSelecting()
      pick(model, 1, 2)
      model.confirm()
      runCurrent()

      prepare.finish(ready = emptyList(), failed = prepare.partsOf())
      runCurrent()

      assertEquals(listOf<Event>(Event.AllFailed), events)
      assertTrue(repository.current.isEmpty())
      assertTrue(notices.posted.isEmpty())
    }

  @Test
  fun taping_stoppedAsTheLastVideoOfANewTapeFailed_saysNoneCouldBePlayedAndShelvesNothing() =
    test {
      val model = model()
      val events = eventsOf(model)
      model.startSelecting()
      pick(model, 1, 2)
      model.confirm()
      runCurrent()

      prepare.stop(failed = prepare.partsOf())
      runCurrent()

      assertEquals(listOf<Event>(Event.AllFailed), events)
      assertTrue(repository.current.isEmpty())
      assertNull(model.state.value.taping)
      assertTrue(notices.posted.isEmpty())
    }
}
