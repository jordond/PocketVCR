package com.pocketvcr.feature.library.ui.grid

import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.model.library.LibraryAccess
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.shelf.ShelfNotice
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.feature.library.ui.grid.VideoGridModel.Event
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Opens the grid where the library cannot be listed, with the videos here before it is drawn.
 */
internal class VideoGridRefusedTest : VideoGridTestBase() {
  private val brought = List(3) { VideoRef.Uri("content://picked/$it") }

  private fun TestScope.refusedModel(addTo: TapeId? = null): VideoGridModel {
    fake.access = LibraryAccess.PickerOnly
    return model(addTo = addTo).also { assertEquals(VideoGridContent.Refused, it.state.value.content) }
  }

  @Test
  fun cancelTaping_browsedFromTheShelfWhereTheLibraryCannotBeListed_leavesTheGrid() =
    test {
      val model = refusedModel()
      val events = eventsOf(model)
      browseAndTape(model, brought, fromShelf = true)
      runCurrent()

      model.cancelTaping()
      runCurrent()

      assertEquals(listOf(Event.Cancelled, Event.Leave), events)
    }

  @Test
  fun keepBrowsing_browsedFromTheShelfWhereTheLibraryCannotBeListed_leavesTheGrid() =
    test {
      val model = refusedModel()
      val events = eventsOf(model)
      browseAndTape(model, brought, fromShelf = true)
      runCurrent()

      model.keepBrowsing()
      runCurrent()

      assertEquals(listOf<Event>(Event.Leave), events)
      assertEquals(emptyList(), prepare.cancelled)
    }

  @Test
  fun taping_everyVideoFailedBrowsedFromTheShelfWhereTheLibraryCannotBeListed_leavesTheGridAndTheShelfTheWord() =
    test {
      val model = refusedModel()
      val events = eventsOf(model)
      browseAndTape(model, brought, fromShelf = true)
      runCurrent()

      prepare.finish(ready = emptyList(), failed = prepare.partsOf())
      runCurrent()

      assertEquals(listOf<Event>(Event.Leave), events)
      assertEquals(listOf(ShelfNotice.NoneCouldBePlayed), notices.posted)
    }

  @Test
  fun cancelTaping_browsedFromTheShelfWhereTheLibraryIsListed_staysOnTheGrid() =
    test {
      val model = model()
      val events = eventsOf(model)
      browseAndTape(model, brought, fromShelf = true)
      runCurrent()

      model.cancelTaping()
      runCurrent()

      assertEquals(listOf<Event>(Event.Cancelled), events)
    }

  @Test
  fun cancelTaping_browsedInAGridThatCannotListTheLibrary_staysOnTheGrid() =
    test {
      val model = refusedModel()
      val events = eventsOf(model)
      browseAndTape(model, brought)
      runCurrent()

      model.cancelTaping()
      runCurrent()

      assertEquals(listOf<Event>(Event.Cancelled), events)
    }

  @Test
  fun keepBrowsing_browsedInAGridThatCannotListTheLibrary_staysOnTheGrid() =
    test {
      val model = refusedModel()
      val events = eventsOf(model)
      browseAndTape(model, brought)
      runCurrent()

      model.keepBrowsing()
      runCurrent()

      assertEquals(emptyList(), events)
    }

  @Test
  fun taping_everyVideoFailedBrowsedInAGridThatCannotListTheLibrary_saysSoAndStaysOnTheGrid() =
    test {
      val model = refusedModel()
      val events = eventsOf(model)
      browseAndTape(model, brought)
      runCurrent()

      prepare.finish(ready = emptyList(), failed = prepare.partsOf())
      runCurrent()

      assertEquals(listOf<Event>(Event.AllFailed), events)
      assertTrue(notices.posted.isEmpty())
    }

  @Test
  fun awaitShelf_beforeTheShelfHasArrived_holdsUntilItIsRead() =
    test {
      val model = model(settled = false)
      var returned = false

      backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) {
        model.awaitShelf()
        returned = true
      }
      assertFalse(returned)
      runCurrent()

      assertTrue(returned)
    }

  @Test
  fun awaitShelf_theShelfCannotBeRead_returns() =
    test {
      val unread =
        object : TapeRepository by repository {
          override val tapes: Flow<List<Tape>> = flow { throw IllegalStateException("unread") }
        }
      val model = model(shelf = unread)
      var returned = false

      backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) {
        model.awaitShelf()
        returned = true
      }
      runCurrent()

      assertTrue(returned)
    }
}
