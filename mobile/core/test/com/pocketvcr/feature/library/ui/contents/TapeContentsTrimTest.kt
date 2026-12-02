package com.pocketvcr.feature.library.ui.contents

import com.pocketvcr.core.data.analytics.FakeAnalytics
import com.pocketvcr.core.model.analytics.AnalyticsEvent
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeLimits
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.feature.library.ui.contents.TapeContentsModel.Event
import com.pocketvcr.ui.trim.TrimDraft
import com.pocketvcr.ui.trim.TrimTab
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

internal class TapeContentsTrimTest : TapeContentsModelTestBase() {
  private suspend fun TestScope.trimming(
    made: Tape,
    index: Int = 1,
    analytics: FakeAnalytics = FakeAnalytics(),
  ): TapeContentsModel {
    trimmable(made)
    val model = open(made, analytics = analytics)
    model.trim(made.parts[index].id)
    runCurrent()
    return model
  }

  private fun part(
    made: Tape,
    index: Int = 1,
  ): TapePart = repository.current.first { it.id == made.id }.parts[index]

  @Test
  fun trim_aVideoThatPlays_opensTheLaneOnItsWholeLengthAndReadsItsStart() =
    test {
      val made = shelve(3)

      val model = trimming(made)

      val lane = assertNotNull(model.state.value.trim)
      assertEquals(made.parts[1].id, lane.part)
      assertEquals(TrimDraft.whole(1.minutes), lane.draft)
      assertFalse(lane.changed)
      assertEquals(listOf(listOf(Duration.ZERO)), player.framesAsked)
      assertNotNull(lane.frame)
    }

  @Test
  fun trim_aVideoThatCannotBeTrimmedHere_opensTheTrimScreen() =
    test {
      val made = shelve(3)
      val model = open(made)
      val events = eventsOf(model)

      model.trim(made.parts[1].id)
      runCurrent()

      assertNull(model.state.value.trim)
      assertEquals(listOf<Any>(Event.FineTrim(made.id, made.parts[1].id)), events)
    }

  @Test
  fun moveTrim_eitherEnd_movesTheDraftAndReadsThePictureAtTheEndHeld() =
    test {
      val made = shelve(3)
      val model = trimming(made)

      model.moveTrim(TrimTab.Start, 10.seconds)
      runCurrent()
      model.moveTrim(TrimTab.End, 40.seconds)
      runCurrent()

      val lane = assertNotNull(model.state.value.trim)
      assertEquals(TrimDraft(10.seconds, 40.seconds, 1.minutes), lane.draft)
      assertEquals(TrimTab.End, lane.held)
      assertEquals(lane.draft.at(TrimTab.End), player.framesAsked.last().single())
      assertEquals(10.seconds, player.framesAsked[1].single())
    }

  @Test
  fun moveTrim_pastTheOtherEnd_stopsAtTheShortestPart() =
    test {
      val made = shelve(3)
      val model = trimming(made)

      model.moveTrim(TrimTab.Start, 2.minutes)

      assertEquals(
        1.minutes - TapeLimits.ShortestPart,
        model.state.value.trim
          ?.draft
          ?.from,
      )
    }

  @Test
  fun resetTrim_afterMoves_putsTheEndsBackAndKeepsTheLane() =
    test {
      val made = shelve(3)
      val model = trimming(made)
      model.moveTrim(TrimTab.Start, 10.seconds)

      model.resetTrim()

      val lane = assertNotNull(model.state.value.trim)
      assertEquals(TrimDraft.whole(1.minutes), lane.draft)
      assertFalse(lane.changed)
    }

  @Test
  fun keepTrim_withAnEndMoved_storesItSendsTrimSavedAndOffersUndo() =
    test {
      val made = shelve(3)
      val analytics = FakeAnalytics()
      val model = trimming(made, analytics = analytics)
      model.moveTrim(TrimTab.Start, 10.seconds)

      model.keepTrim()
      runCurrent()

      assertNull(model.state.value.trim)
      assertEquals(10.seconds, part(made).from)
      assertNull(part(made).to)
      assertEquals(
        listOf(AnalyticsEvent.TrimSaved(startMoved = true, endMoved = false)),
        analytics.all<AnalyticsEvent.TrimSaved>(),
      )
      assertEquals(TrimmedPart(made.parts[1].id, from = null, to = null), model.state.value.offers.trimmed)
    }

  @Test
  fun keepTrim_withNothingMoved_storesNothingAndOffersNothing() =
    test {
      val made = shelve(3)
      val analytics = FakeAnalytics()
      val model = trimming(made, analytics = analytics)

      model.keepTrim()
      runCurrent()

      assertNull(model.state.value.trim)
      assertNull(model.state.value.offers.trimmed)
      assertTrue(analytics.events.isEmpty())
    }

  @Test
  fun keepTrim_thenFine_storesTheTrimAndOpensTheTrimScreen() =
    test {
      val made = shelve(3)
      val model = trimming(made)
      val events = eventsOf(model)
      model.moveTrim(TrimTab.End, 30.seconds)

      model.keepTrim(thenFine = true)
      runCurrent()

      assertEquals(30.seconds, part(made).to)
      assertEquals(Event.FineTrim(made.id, made.parts[1].id), events.filterIsInstance<Event>().single())
    }

  @Test
  fun leaveTrim_withAnEndMoved_keepsNothing() =
    test {
      val made = shelve(3)
      val model = trimming(made)
      model.moveTrim(TrimTab.Start, 10.seconds)

      model.leaveTrim()
      runCurrent()

      assertNull(model.state.value.trim)
      assertNull(part(made).from)
      assertNull(model.state.value.offers.trimmed)
    }

  @Test
  fun undoTrim_whileOffered_putsTheOldTrimBackAndEndsTheOffer() =
    test {
      val made = shelve(3)
      val model = trimming(made)
      model.moveTrim(TrimTab.Start, 10.seconds)
      model.keepTrim()
      runCurrent()

      model.undoTrim()
      runCurrent()

      assertNull(part(made).from)
      assertNull(model.state.value.offers.trimmed)
    }

  @Test
  fun undoTrim_afterTwoTrimsOfOneVideo_putsBackTheTrimBeforeTheFirst() =
    test {
      val made = shelve(3)
      val model = trimming(made)
      model.moveTrim(TrimTab.Start, 10.seconds)
      model.keepTrim()
      runCurrent()
      model.trim(made.parts[1].id)
      runCurrent()
      model.moveTrim(TrimTab.Start, 20.seconds)
      model.keepTrim()
      runCurrent()

      model.undoTrim()
      runCurrent()

      assertNull(part(made).from)
    }

  @Test
  fun offer_afterTheUndoWindow_isGoneAndTheTrimStays() =
    test {
      val made = shelve(3)
      val model = trimming(made)
      model.moveTrim(TrimTab.Start, 10.seconds)
      model.keepTrim()
      runCurrent()

      advanceTimeBy(TapeLimits.UndoWindow + 1.milliseconds)

      assertNull(model.state.value.offers.trimmed)
      assertEquals(10.seconds, part(made).from)
    }

  @Test
  fun trim_theVideoTakenOffWhileItsLaneIsOpen_closesTheLane() =
    test {
      val made = shelve(3)
      val model = trimming(made)

      model.takeOff(made.parts[1].id)
      runCurrent()

      assertNull(model.state.value.trim)
    }

  @Test
  fun leave_withALaneOpen_closesThePlayerAndItsPictures() =
    test {
      val made = shelve(3)
      val model = trimming(made)

      leave(model)

      assertTrue(player.closed)
      assertEquals(listOf(Duration.ZERO), player.framesClosed)
    }
}
