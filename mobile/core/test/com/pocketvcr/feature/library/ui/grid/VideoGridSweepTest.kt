package com.pocketvcr.feature.library.ui.grid

import com.pocketvcr.core.model.membership.Gate
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.feature.library.ui.grid.VideoGridModel.Event
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class VideoGridSweepTest : VideoGridTestBase() {
  @Test
  fun sweep_whileNotSelecting_startsSelectingWithThatVideoFirst() =
    test {
      val model = model()

      model.sweep(id(3))
      runCurrent()

      assertTrue(model.state.value.selecting)
      assertEquals(listOf(id(3)), model.state.value.picked)
    }

  @Test
  fun sweep_addsInTheOrderSweptAndNeverUnpicks() =
    test {
      val model = model()

      listOf(2, 5, 2, 1, 5).forEach { model.sweep(id(it)) }
      runCurrent()

      assertEquals(listOf(id(2), id(5), id(1)), model.state.value.picked)
    }

  @Test
  fun sweep_whileSelecting_addsAfterWhatWasTapped() =
    test {
      val model = model()
      model.startSelecting()
      pick(model, 4)

      model.sweep(id(0))
      runCurrent()

      assertEquals(listOf(id(4), id(0)), model.state.value.picked)
    }

  @Test
  fun sweep_aGuestWithAFullShelf_opensTheGateAndLeavesTheGridAsItWas() =
    test {
      membership.standing.value = Standing()
      shelfOf(6)
      val model = model()
      val events = eventsOf(model)

      model.sweep(id(1))
      runCurrent()

      assertTrue(!model.state.value.selecting)
      assertEquals(emptyList(), model.state.value.picked)
      assertEquals(listOf<Event>(Event.OpenGate(Gate.Shelf)), events)
    }

  @Test
  fun sweep_pastTheShelfLimit_stopsQuietly() =
    test {
      membership.standing.value = Standing()
      shelfOf(5)
      val model = model()
      val events = eventsOf(model)

      model.sweep(id(1))
      model.sweep(id(2))
      model.sweep(id(3))
      runCurrent()

      assertEquals(listOf(id(1)), model.state.value.picked)
      assertEquals(emptyList(), events)
    }
}
