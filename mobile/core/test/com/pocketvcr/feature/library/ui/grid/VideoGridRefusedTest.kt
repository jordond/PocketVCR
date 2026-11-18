package com.pocketvcr.feature.library.ui.grid

import com.pocketvcr.core.domain.library.LibraryAccess
import com.pocketvcr.core.domain.membership.Gate
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.tape.AddTapeOutcome
import com.pocketvcr.core.domain.tape.FakeAddTape
import com.pocketvcr.core.domain.tape.ShelfNotice
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeLimits
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.feature.library.ui.grid.VideoGridModel.Event
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** The grid as the shelf's picker opens it: the library cannot be listed, and the videos are here before it is drawn. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class VideoGridRefusedTest : VideoGridTestBase() {
  private val brought = List(3) { VideoRef.Uri("content://picked/$it") }

  private fun TestScope.refusedModel(): VideoGridModel {
    fake.access = LibraryAccess.PickerOnly
    return model().also { assertEquals(VideoGridContent.Refused, it.state.value.content) }
  }

  @Test
  fun cancelTaping_browsedFromTheShelfWhereTheLibraryCannotBeListed_leavesTheGrid() =
    test {
      val model = refusedModel()
      val events = eventsOf(model)
      model.browsed(brought, fromShelf = true)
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
      model.browsed(brought, fromShelf = true)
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
      model.browsed(brought, fromShelf = true)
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
      model.browsed(brought, fromShelf = true)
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
      model.browsed(brought)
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
      model.browsed(brought)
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
      model.browsed(brought)
      runCurrent()

      prepare.finish(ready = emptyList(), failed = prepare.partsOf())
      runCurrent()

      assertEquals(listOf<Event>(Event.AllFailed), events)
      assertTrue(notices.posted.isEmpty())
    }

  @Test
  fun awaitShelf_beforeTheShelfHasArrived_holdsBrowsedVideosUntilAGuestsRoomIsKnown() =
    test {
      membership.standing.value = Standing()
      shelfOf(4)
      val model = model(settled = false)
      assertEquals(0, model.state.value.shelfVideos)

      backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) {
        model.awaitShelf()
        model.browsed(List(5) { VideoRef.Uri("content://picked/$it") })
      }
      assertNull(model.state.value.overLimit)
      assertNull(model.state.value.taping)
      runCurrent()

      val over = model.state.value.overLimit
      assertEquals(PickBound.Shelf, over?.bound)
      assertEquals(2, over?.fit)
      assertEquals(3, over?.leftOff?.size)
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

  @Test
  fun taping_theShelfFilledMeanwhileBrowsedFromTheShelf_opensTheGateAndLeavesTheGrid() =
    test {
      fake.access = LibraryAccess.PickerOnly
      val model = model(FakeAddTape { AddTapeOutcome.ShelfFull })
      val events = eventsOf(model)

      model.browsed(brought, fromShelf = true)
      runCurrent()

      assertEquals(listOf(Event.OpenGate(Gate.Shelf), Event.Leave), events)
    }

  @Test
  fun dismissOverLimit_noneFittedBrowsedFromTheShelf_leavesTheGrid() =
    test {
      val tape = tapeOfVideos(*IntArray(TapeLimits.MostVideos) { it })
      val model = refusedModel()
      val events = eventsOf(model)
      model.addTo(tape.id)
      runCurrent()
      model.browsed(brought, fromShelf = true)
      runCurrent()
      assertEquals(
        Proceed.Nothing,
        model.state.value.overLimit
          ?.proceed,
      )
      assertTrue(events.isEmpty())

      model.dismissOverLimit()
      runCurrent()

      assertEquals(listOf<Event>(Event.Leave), events)
    }

  @Test
  fun dismissOverLimit_whatFittedFailedBrowsedFromTheShelf_leavesTheGridAndTheShelfTheWord() =
    test {
      membership.standing.value = Standing()
      shelfOf(4)
      val model = refusedModel()
      val events = eventsOf(model)
      prepare.hold = CompletableDeferred()
      model.browsed(brought.take(2), fromShelf = true)
      runCurrent()
      // The shelf fills from somewhere else after the room was worked out, so one is left off.
      repository.addVideo(VideoRef.Uri("content://shelf/late"), 1.minutes)
      prepare.hold?.complete(Unit)
      runCurrent()
      assertEquals(
        1,
        model.state.value.overLimit
          ?.leftOff
          ?.size,
      )

      prepare.finish(ready = emptyList(), failed = prepare.partsOf())
      runCurrent()
      assertEquals(
        Proceed.Lost,
        model.state.value.overLimit
          ?.proceed,
      )
      model.dismissOverLimit()
      runCurrent()

      assertEquals(listOf<Event>(Event.Leave), events)
      assertEquals(listOf(ShelfNotice.NoneCouldBePlayed), notices.posted)
    }

  @Test
  fun taping_whatFittedFailsAfterTheLeftOffDialogWasClosed_leavesTheShelfTheWord() =
    test {
      membership.standing.value = Standing()
      shelfOf(4)
      val model = refusedModel()
      prepare.hold = CompletableDeferred()
      model.browsed(brought.take(2), fromShelf = true)
      runCurrent()
      repository.addVideo(VideoRef.Uri("content://shelf/late"), 1.minutes)
      prepare.hold?.complete(Unit)
      runCurrent()
      model.dismissOverLimit()
      runCurrent()
      assertTrue(notices.posted.isEmpty())

      prepare.finish(ready = emptyList(), failed = prepare.partsOf())
      runCurrent()

      assertEquals(listOf(ShelfNotice.NoneCouldBePlayed), notices.posted)
    }

  @Test
  fun dismissOverLimit_ofAReleasedRunWhileAnotherTapingIsUp_doesNotLeaveTheGrid() =
    test {
      val tape = tapeOfVideos(0, 3)
      val model = refusedModel()
      val events = eventsOf(model)
      model.addTo(tape.id)
      runCurrent()
      val first = CompletableDeferred<Unit>()
      prepare.hold = first
      model.browsed(brought.take(2), fromShelf = true)
      runCurrent()
      addParts(tape, List(TapeLimits.MostVideos - 3) { VideoRef.Uri("content://other/$it") })
      model.keepBrowsing()
      runCurrent()
      assertEquals(listOf<Event>(Event.Leave), events)
      prepare.hold = null
      model.browsed(brought.takeLast(1))
      runCurrent()
      first.complete(Unit)
      runCurrent()
      assertTrue(model.state.value.taping != null)
      assertEquals(
        Proceed.Nothing,
        model.state.value.overLimit
          ?.proceed,
      )

      model.dismissOverLimit()
      runCurrent()

      assertEquals(listOf<Event>(Event.Leave), events)
    }
}
