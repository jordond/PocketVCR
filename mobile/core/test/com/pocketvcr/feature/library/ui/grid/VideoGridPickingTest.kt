package com.pocketvcr.feature.library.ui.grid

import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.model.membership.Gate
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapeLimits
import com.pocketvcr.core.model.tape.add.TapeReuse
import com.pocketvcr.feature.library.ui.grid.VideoGridModel.Event
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

internal class VideoGridPickingTest : VideoGridTestBase() {
  @Test
  fun selecting_startsOffAndStopClearsWhatWasPicked() =
    test {
      val model = model()
      assertTrue(!model.state.value.selecting)

      model.startSelecting()
      pick(model, 1, 2)
      assertTrue(model.state.value.selecting)
      assertEquals(listOf(id(1), id(2)), model.state.value.picked)

      model.stopSelecting()

      assertTrue(!model.state.value.selecting)
      assertEquals(emptyList(), model.state.value.picked)
    }

  @Test
  fun toggle_whileNotSelecting_picksNothing() =
    test {
      val model = model()

      pick(model, 1)

      assertEquals(emptyList(), model.state.value.picked)
    }

  @Test
  fun toggle_picksInTheOrderTappedAndUnpickingRenumbersTheRest() =
    test {
      val model = model()
      model.startSelecting()

      pick(model, 4, 1, 7)
      assertEquals(listOf(id(4), id(1), id(7)), model.state.value.picked)

      pick(model, 1)

      assertEquals(listOf(id(4), id(7)), model.state.value.picked)
    }

  @Test
  fun action_followsHowManyArePicked() =
    test {
      val model = model()
      model.startSelecting()
      assertEquals(PickAction.None, model.state.value.action)
      assertTrue(!model.state.value.action.enabled)

      pick(model, 1)
      assertEquals(PickAction.Put(1), model.state.value.action)

      pick(model, 2, 3)
      assertEquals(PickAction.Put(3), model.state.value.action)
    }

  @Test
  fun bar_forAMemberCountsAgainstTheTapesLimit() =
    test {
      val model = model()
      model.startSelecting()
      pick(model, 1, 2, 3)

      val limits = model.state.value.limits

      assertEquals(PickBound.Tape, limits.bound)
      assertEquals(3, limits.count)
      assertEquals(TapeLimits.MostVideos, limits.limit)
      assertEquals(TapeLimits.MostVideos - 3, limits.left)
    }

  @Test
  fun toggle_pastTheTapesLimit_isNotPickedAndTheNoteSaysTheTapeIsFull() =
    test {
      val model = model()
      model.startSelecting()
      val before = (0 until TapeLimits.MostVideos).toList().toIntArray()
      pick(model, *before)
      assertEquals(PickNote.TapeFull, model.state.value.note)
      val events = eventsOf(model)

      pick(model, TapeLimits.MostVideos)

      assertEquals(TapeLimits.MostVideos, model.state.value.picked.size)
      assertEquals(0, model.state.value.limits.left)
      assertEquals(emptyList(), events)
    }

  @Test
  fun bar_forAGuestWhoseShelfIsTighter_countsTheShelf() =
    test {
      membership.standing.value = Standing()
      shelfOf(4)
      val model = model()
      model.startSelecting()

      pick(model, 1, 2)

      val limits = model.state.value.limits
      assertEquals(PickBound.Shelf, limits.bound)
      assertEquals(6, limits.count)
      assertEquals(6, limits.limit)
      assertEquals(0, limits.left)
      assertEquals(PickNote.ShelfFull, model.state.value.note)
    }

  @Test
  fun toggle_aGuestPastTheShelfLimit_opensTheGateAndPicksNothing() =
    test {
      membership.standing.value = Standing()
      shelfOf(5)
      val model = model()
      model.startSelecting()
      pick(model, 1)
      val events = eventsOf(model)

      pick(model, 2)

      assertEquals(listOf(id(1)), model.state.value.picked)
      assertEquals(listOf<Event>(Event.OpenGate(Gate.Shelf)), events)
    }

  @Test
  fun bar_forAGuestWithRoom_stillCountsTheShelfBecauseItIsTighter() =
    test {
      membership.standing.value = Standing()
      val model = model()
      model.startSelecting()

      pick(model, 1)

      val limits = model.state.value.limits
      assertEquals(PickBound.Shelf, limits.bound)
      assertEquals(1, limits.count)
      assertEquals(5, limits.left)
    }

  @Test
  fun addTo_startsSelectingAndTheCountStartsFromWhatTheTapeHolds() =
    test {
      val tape = tapeOfVideos(0, 3, 6, 7)
      val model = model(addTo = tape.id)

      runCurrent()

      assertTrue(model.state.value.selecting)
      assertEquals(
        tape.id,
        model.state.value.target
          ?.tape
          ?.id,
      )
      assertEquals(4, model.state.value.limits.count)
      pick(model, 1, 4)
      assertEquals(6, model.state.value.limits.count)
      assertEquals(PickAction.Add(2), model.state.value.action)
    }

  @Test
  fun addTo_videosOnThatTapeCannotBePicked() =
    test {
      val tape = tapeOfVideos(0, 3)
      val model = model(addTo = tape.id)
      runCurrent()

      pick(model, 0, 3, 5)

      assertEquals(setOf(id(0), id(3)), model.state.value.onTape)
      assertEquals(listOf(id(5)), model.state.value.picked)
    }

  @Test
  fun stopSelecting_whileAddingToATape_goesBackAndKeepsThePicks() =
    test {
      val tape = tapeOfVideos(0)
      val model = model(addTo = tape.id)
      val events = eventsOf(model)
      runCurrent()
      pick(model, 2)

      model.stopSelecting()
      runCurrent()

      assertEquals(listOf<Event>(Event.Back), events)
      assertTrue(model.state.value.selecting)
      assertEquals(listOf(id(2)), model.state.value.picked)
    }

  @Test
  fun addTo_aTapeThatIsGone_leavesTheGrid() =
    test {
      val model = model(addTo = TapeId("gone"))
      val events = eventsOf(model)
      runCurrent()

      assertEquals(listOf<Event>(Event.Leave), events)
    }

  @Test
  fun toggle_aVideoThatIsOnTheShelf_canStillBePickedForAnotherTape() =
    test {
      val shelf = repository.addVideo(fake.videos[3].video, 1.minutes)
      val model = model()
      assertEquals(mapOf(id(3) to shelf.id), model.state.value.onShelf)
      model.startSelecting()

      pick(model, 3)

      assertEquals(listOf(id(3)), model.state.value.picked)
    }

  @Test
  fun bar_forAGuest_countsAVideoOnTwoTapesTwice() =
    test {
      membership.standing.value = Standing()
      repository.addVideo(fake.videos[3].video, 1.minutes)
      val model = model()
      model.startSelecting()

      pick(model, 3)

      val limits = model.state.value.limits
      assertEquals(2, limits.count)
      assertEquals(4, limits.left)
    }

  @Test
  fun onShelf_aVideoThatIsTheOnlyOneOnTwoTapes_isTheNewestTape() =
    test {
      val older = repository.addVideo(fake.videos[3].video, 1.minutes)
      val newer = repository.addVideo(fake.videos[3].video, 1.minutes, reuse = TapeReuse.Never)
      val model = model()

      assertEquals(mapOf(id(3) to newer.id), model.state.value.onShelf)
      assertTrue(older.id != newer.id)
    }

  @Test
  fun reload_dropsAPickedVideoThatIsGone() =
    test {
      val model = model()
      model.startSelecting()
      pick(model, 1, 2, 3)
      model.leave()

      fake.videos = fake.videos.filter { it.id != id(2) }
      model.resume()
      runCurrent()

      assertEquals(listOf(id(1), id(3)), model.state.value.picked)
      assertEquals(PickAction.Put(2), model.state.value.action)
    }
}
