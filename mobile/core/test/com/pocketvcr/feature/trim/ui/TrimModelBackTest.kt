package com.pocketvcr.feature.trim.ui

import com.pocketvcr.feature.trim.ui.TrimModel.Event
import com.pocketvcr.navigation.TrimOrigin
import com.pocketvcr.ui.trim.TrimTab
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

internal class TrimModelBackTest : TrimModelTestBase() {
  @Test
  fun back_withNoChange_justLeaves() =
    test {
      val model = open(shelve())
      val events = eventsOf(model)

      model.back()
      runCurrent()

      assertFalse(model.state.value.asking)
      assertEquals(listOf<Event>(Event.Leave), events)
    }

  @Test
  fun back_withAChange_asksAndDoesNotLeave() =
    test {
      val model = open(shelve(), at = 114.seconds)
      val events = eventsOf(model)
      model.stamp(TrimTab.Start)

      model.back()
      runCurrent()

      assertTrue(model.state.value.asking)
      assertTrue(events.isEmpty())
    }

  @Test
  fun back_withAChangeThatWasUndone_justLeaves() =
    test {
      val model = open(shelve(), at = 114.seconds)
      val events = eventsOf(model)
      model.stamp(TrimTab.Start)
      model.moveTo(0.seconds)
      model.stamp(TrimTab.Start)

      model.back()
      runCurrent()

      assertFalse(model.state.value.asking)
      assertEquals(listOf<Event>(Event.Leave), events)
    }

  @Test
  fun back_withAStoredTrimThatDidNotFitAndNoChangeOfMine_justLeaves() =
    test {
      val made = shelve()
      repository.setTrim(made.id, made.parts[0].id, 10.seconds, 50.seconds)
      probes(30.seconds)
      copies.store(made.parts[0].video, info(30.seconds))
      val model = open(made)
      val events = eventsOf(model)

      model.back()
      runCurrent()

      assertEquals(listOf<Event>(Event.Leave), events)
    }

  @Test
  fun carryOn_afterTheQuestion_closesItAndKeepsTheDraft() =
    test {
      val model = open(shelve(), at = 114.seconds)
      model.stamp(TrimTab.Start)
      model.back()

      model.carryOn()

      assertFalse(model.state.value.asking)
      assertEquals(114.seconds, model.draft().from)
    }

  @Test
  fun leave_dontKeepIt_writesNothing() =
    test {
      val made = shelve()
      val model = open(made, at = 114.seconds)
      val events = eventsOf(model)
      model.stamp(TrimTab.Start)
      model.back()

      model.leave()
      runCurrent()

      assertEquals(listOf<Event>(Event.Leave), events)
      assertNull(part(made).from)
    }

  @Test
  fun keep_fromTheQuestion_writesAndLeaves() =
    test {
      val made = shelve()
      val model = open(made, at = 114.seconds)
      val events = eventsOf(model)
      model.stamp(TrimTab.Start)
      model.back()

      model.keep()
      runCurrent()

      assertFalse(model.state.value.asking)
      assertEquals(114.seconds, part(made).from)
      assertEquals(listOf<Event>(Event.Leave), events)
    }

  @Test
  fun back_whileTheCopyIsBeingMade_justLeaves() =
    test {
      val made = shelve(copied = false)
      prepare.copyGate = CompletableDeferred()
      val model = open(made)
      val events = eventsOf(model)

      model.back()
      runCurrent()

      assertEquals(listOf<Event>(Event.Leave), events)
    }

  @Test
  fun back_fromThePlayerWithAChange_asksLikeFromTheShelf() =
    test {
      val model = open(shelve(), at = 114.seconds, origin = TrimOrigin.Player)
      model.stamp(TrimTab.Start)

      model.back()

      assertTrue(model.state.value.asking)
    }
}
