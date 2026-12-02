package com.pocketvcr.feature.library.ui.contents

import com.pocketvcr.core.model.tape.LabelOrigin
import com.pocketvcr.core.model.tape.NewPart
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeLimits
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.BlankImageBitmap
import com.pocketvcr.feature.library.ui.contents.TapeContentsModel.Event
import com.pocketvcr.ui.contents.moved
import com.pocketvcr.ui.contents.reconciled
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

internal class TapeContentsMoveTest : TapeContentsModelTestBase() {
  @Test
  fun move_upDownAndADragByOne_giveTheSameOrder() =
    test {
      val made = shelve(4)
      val ids = parts(made)
      val model = open(made)
      val events = eventsOf(model)

      model.move(ids[2], 1)
      runCurrent()
      val afterUp = model.order()
      model.undoMove()
      runCurrent()
      model.move(ids[1], 2)
      runCurrent()

      assertEquals(listOf(ids[0], ids[2], ids[1], ids[3]), afterUp)
      assertEquals(afterUp, model.order())
    }

  @Test
  fun moved_dragPreview_numbersAndStartsAreTheOnesTheMoveWillHave() =
    test {
      val made = shelve(4)
      repository.setTrim(made.id, made.parts[2].id, 0.seconds, 20.seconds)
      access.gone = setOf(made.parts[1].video)
      val model = open(made)
      val before = model.state.value.rows

      val preview = before.moved(from = 2, to = 0)
      model.move(made.parts[2].id, 0)
      runCurrent()

      assertEquals(
        model.state.value.rows
          .map { it.id },
        preview.map { it.id },
      )
      assertEquals(
        model.state.value.rows
          .map { it.number },
        preview.map { it.number },
      )
      assertEquals(
        model.state.value.rows
          .map { it.start },
        preview.map { it.start },
      )
      assertEquals(
        model.state.value.rows
          .map { it.color },
        preview.map { it.color },
      )
    }

  @Test
  fun move_toWhereItIs_changesNothingAndSaysNothing() =
    test {
      val made = shelve(3)
      val model = open(made)
      val events = eventsOf(model)

      model.move(made.parts[1].id, 1)
      model.move(made.parts[1].id, 7)
      runCurrent()

      assertTrue(events.isEmpty())
      assertEquals(parts(made), model.order())
    }

  @Test
  fun undoMove_givenThePreviousOrder_putsTheTapeBackAsItWas() =
    test {
      val made = shelve(3)
      val ids = parts(made)
      val model = open(made)
      val events = eventsOf(model)

      model.move(ids[0], 2)
      runCurrent()
      val moved = events.filterIsInstance<ShownOffer.Moved>().single()
      model.undoMove()
      runCurrent()

      assertEquals(ids, moved.previous)
      assertEquals(ids, model.order())
    }

  @Test
  fun labelOffer_severalChangesOfTheFirstVideo_areOneOfferThatLastsItsTimeFromTheLast() =
    test {
      val made = shelve(3)
      val ids = parts(made)
      val model = open(made)
      val events = eventsOf(model)

      model.move(ids[2], 0)
      runCurrent()
      advanceTimeBy(LabelOfferTime - 1.seconds)
      model.move(ids[1], 0)
      runCurrent()
      model.move(ids[2], 0)
      runCurrent()

      assertEquals(1, events.count { it is ShownOffer.Label })
      advanceTimeBy(LabelOfferTime - 1.seconds)
      runCurrent()
      assertEquals(LabelOffer.OldFirst, model.state.value.offers.label)
      advanceTimeBy(1.seconds)
      runCurrent()
      assertNull(model.state.value.offers.label)
    }

  @Test
  fun labelOffer_theFirstVideoIsFirstAgain_isDropped() =
    test {
      val made = shelve(3)
      val ids = parts(made)
      val model = open(made)

      model.move(ids[2], 0)
      runCurrent()
      assertEquals(LabelOffer.OldFirst, model.state.value.offers.label)
      model.move(ids[0], 0)
      runCurrent()

      assertNull(model.state.value.offers.label)
    }

  @Test
  fun labelOffer_afterAReorder_saysTheVideoThatUsedToBeFirst() =
    test {
      val made = shelve(3)
      val model = open(made)

      model.move(made.parts[1].id, 0)
      runCurrent()

      assertEquals(LabelOffer.OldFirst, model.state.value.offers.label)
    }

  @Test
  fun labelOffer_afterTheFirstVideosStartIsCut_saysTheOldStart() =
    test {
      val made = shelve(3)
      val model = open(made)

      repository.setTrim(made.id, made.parts[0].id, 10.seconds, null)
      runCurrent()

      assertEquals(LabelOffer.OldStart, model.state.value.offers.label)
    }

  @Test
  fun labelOffer_afterALaterVideosStartIsCut_offersNothing() =
    test {
      val made = shelve(3)
      val model = open(made)

      repository.setTrim(made.id, made.parts[1].id, 10.seconds, null)
      runCurrent()

      assertNull(model.state.value.offers.label)
    }

  @Test
  fun labelOffer_afterAnUndoOfTheMove_isNotOfferedAgain() =
    test {
      val made = shelve(3)
      val ids = parts(made)
      val model = open(made)
      val events = eventsOf(model)
      model.move(ids[2], 0)
      runCurrent()
      val moved = events.filterIsInstance<ShownOffer.Moved>().single()

      model.undoMove()
      runCurrent()

      assertEquals(1, events.count { it is ShownOffer.Label })
    }

  @Test
  fun labelOffer_afterASuccessfulUpdateLabel_isNotOfferedAgain() =
    test {
      val made = shelve(3)
      val ids = parts(made)
      val model = open(made)
      val events = eventsOf(model)
      labels.picture = BlankImageBitmap()
      model.move(ids[2], 0)
      runCurrent()

      model.updateLabel()
      runCurrent()
      val reopened = eventsOf(open(repository.tape(made.id).first()!!))

      assertEquals(1, events.count { it is ShownOffer.Label })
      assertTrue(reopened.none { it is ShownOffer.Label })
    }

  @Test
  fun labelOffer_openedOnALabelThatIsAlreadyOutdated_isOffered() =
    test {
      val made = shelve(3, labelled = false)
      repository.setLabelOrigin(made.id, LabelOrigin(PartId("another"), Duration.ZERO))

      val events = eventsOf(open(made))

      assertEquals(1, events.count { it is ShownOffer.Label })
    }

  @Test
  fun labelOffer_openedOnACurrentLabel_isNotOffered() =
    test {
      val made = shelve(3)

      val events = eventsOf(open(made))

      assertTrue(events.none { it is ShownOffer.Label })
    }

  @Test
  fun labelOffer_firstVideoIsGone_isNotOffered() =
    test {
      val made = shelve(3, labelled = false)
      repository.setLabelOrigin(made.id, LabelOrigin(PartId("another"), Duration.ZERO))
      access.gone = setOf(made.parts[0].video)

      val events = eventsOf(open(made))

      assertTrue(events.none { it is ShownOffer.Label })
    }

  @Test
  fun labelOffer_firstVideosEndCut_isNotOffered() =
    test {
      val made = shelve(3)
      val model = open(made)
      val events = eventsOf(model)

      repository.setTrim(made.id, made.parts[0].id, null, 10.seconds)
      runCurrent()

      assertTrue(events.none { it is ShownOffer.Label })
    }

  @Test
  fun updateLabel_labelCanBeMade_asksForItWithoutAFailure() =
    test {
      val made = shelve(2)
      val model = open(made)
      val events = eventsOf(model)
      labels.picture = BlankImageBitmap()

      model.updateLabel()
      runCurrent()

      assertEquals(listOf(made.id), labels.updated)
      assertTrue(events.none { it is Event.LabelNotUpdated })
    }

  @Test
  fun updateLabel_labelCannotBeMade_saysSo() =
    test {
      val made = shelve(2)
      val model = open(made)
      val events = eventsOf(model)

      model.updateLabel()
      runCurrent()

      assertEquals(1, events.count { it is Event.LabelNotUpdated })
    }

  @Test
  fun labelOffer_firstVideoStaysFirst_isNotOffered() =
    test {
      val made = shelve(3)
      val model = open(made)
      val events = eventsOf(model)

      model.move(made.parts[2].id, 1)
      runCurrent()

      assertTrue(events.none { it is ShownOffer.Label })
    }

  @Test
  fun labelOffer_firstVideoTakenOff_isOffered() =
    test {
      val made = shelve(3)
      val model = open(made)
      val events = eventsOf(model)

      model.takeOff(made.parts[0].id)
      runCurrent()

      assertEquals(1, events.count { it is ShownOffer.Label })
    }

  @Test
  fun labelOffer_firstVideosStartCutElsewhere_isOffered() =
    test {
      val made = shelve(3)
      val model = open(made)
      val events = eventsOf(model)

      repository.setTrim(made.id, made.parts[0].id, 10.seconds, null)
      runCurrent()

      assertEquals(1, events.count { it is ShownOffer.Label })
    }

  @Test
  fun left_tapeRemovedFromTheShelf_isSaid() =
    test {
      val made = shelve(2)
      val model = open(made)
      val events = eventsOf(model)

      repository.remove(made.id)
      runCurrent()

      assertEquals(listOf<Event>(Event.Left), events)
    }

  @Test
  fun move_upThreeTimesInARow_offersOneUndoBackToTheFirstOrder() =
    test {
      val made = shelve(5)
      val ids = parts(made)
      val model = open(made)
      val events = eventsOf(model)

      model.move(ids[4], 3)
      runCurrent()
      model.move(ids[4], 2)
      runCurrent()
      model.move(ids[4], 1)
      runCurrent()
      val offered = events.filterIsInstance<ShownOffer.Moved>()
      model.undoMove()
      runCurrent()

      assertEquals(listOf(ids), offered.map { it.previous })
      assertEquals(ids, model.order())
      assertNull(model.state.value.offers.moved)
    }

  @Test
  fun move_afterTheOfferWasClosed_startsANewOffer() =
    test {
      val made = shelve(4)
      val ids = parts(made)
      val model = open(made)
      val events = eventsOf(model)

      model.move(ids[3], 2)
      runCurrent()
      advanceTimeBy(TapeLimits.UndoWindow)
      runCurrent()
      model.move(ids[3], 1)
      runCurrent()

      assertEquals(
        listOf(ids, listOf(ids[0], ids[1], ids[3], ids[2])),
        events.filterIsInstance<ShownOffer.Moved>().map { it.previous },
      )
    }

  @Test
  fun undoMove_aVideoWasTakenOffSince_putsTheOthersBackInTheirOrder() =
    test {
      val made = shelve(4)
      val ids = parts(made)
      val model = open(made)
      val events = eventsOf(model)
      model.move(ids[3], 0)
      runCurrent()
      val moved = events.filterIsInstance<ShownOffer.Moved>().single()
      model.takeOff(ids[1])
      runCurrent()

      model.undoMove()
      runCurrent()

      assertEquals(listOf(ids[0], ids[2], ids[3]), model.order())
    }

  @Test
  fun undoMove_aVideoWasTakenOffAndPutBackSince_putsTheTapeBackInTheOrderItHad() =
    test {
      val made = shelve(4)
      val ids = parts(made)
      val model = open(made)
      val events = eventsOf(model)
      model.move(ids[3], 0)
      runCurrent()
      val moved = events.filterIsInstance<ShownOffer.Moved>().single()
      model.takeOff(ids[1])
      runCurrent()
      model.putBack()
      runCurrent()

      model.undoMove()
      runCurrent()

      assertEquals(ids, model.order())
    }

  @Test
  fun undoMove_aVideoWasAddedSince_keepsItLast() =
    test {
      val made = shelve(3)
      val ids = parts(made)
      val model = open(made)
      val events = eventsOf(model)
      model.move(ids[2], 0)
      runCurrent()
      val moved = events.filterIsInstance<ShownOffer.Moved>().single()
      val added = repository.addParts(made.id, listOf(NewPart(VideoRef.File("new.mp4"), 1.minutes, recordedAt = null)))
      runCurrent()

      model.undoMove()
      runCurrent()

      assertEquals(ids + added.map { it.id }, model.order())
    }

  @Test
  fun reconciled_anOrderAgainstTheVideosOnTheTape_dropsWhatWentAndAppendsWhatCame() {
    val a = PartId("a")
    val b = PartId("b")
    val c = PartId("c")
    val d = PartId("d")

    assertEquals(listOf(c, a, d), listOf(c, b, a).reconciled(listOf(a, c, d)))
    assertEquals(listOf(b, a), listOf(b, a).reconciled(listOf(a, b)))
  }

  @Test
  fun move_theOfferRunsItsTimeFromTheLastMove_thenThereIsNothingToUndo() =
    test {
      val made = shelve(4)
      val ids = parts(made)
      val model = open(made)

      model.move(ids[3], 2)
      runCurrent()
      advanceTimeBy(TapeLimits.UndoWindow - 1.seconds)
      model.move(ids[3], 1)
      runCurrent()
      advanceTimeBy(TapeLimits.UndoWindow - 1.seconds)
      runCurrent()
      assertEquals(ids, model.state.value.offers.moved)
      advanceTimeBy(1.seconds)
      runCurrent()

      assertNull(model.state.value.offers.moved)
      model.undoMove()
      runCurrent()
      assertEquals(listOf(ids[0], ids[3], ids[1], ids[2]), model.order())
    }
}
