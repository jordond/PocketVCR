package com.pocketvcr.feature.library.ui.contents

import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.membership.GuestLimits
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.tape.NewPart
import com.pocketvcr.core.model.tape.TapeLimits
import com.pocketvcr.core.model.tape.prepare.PrepareBatch
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.model.tape.prepare.PreparingPart
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.feature.library.ui.contents.TapeContentsModel.Event
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

internal class TapeContentsOffersTest : TapeContentsModelTestBase() {
  private fun List<Any>.takenOff() = filterIsInstance<ShownOffer.TakenOff>()

  @Test
  fun takeOff_theOnlyVideo_isNotTakenOff() =
    test {
      val made = shelve(1)
      val model = open(made)
      val events = eventsOf(model)

      model.takeOff(made.parts[0].id)
      runCurrent()

      assertEquals(
        1,
        repository.current
          .single()
          .parts.size,
      )
      assertTrue(events.isEmpty())
    }

  @Test
  fun takeOff_andPutBack_restoreThePositionAndTheTrim() =
    test {
      val made = shelve(4)
      val ids = parts(made)
      repository.setTrim(made.id, ids[1], 5.seconds, 25.seconds)
      val model = open(made)
      val events = eventsOf(model)

      model.takeOff(ids[1])
      runCurrent()
      val removed = events.takenOff().single().removed
      assertEquals(listOf(ids[0], ids[2], ids[3]), model.order())
      model.putBack()
      runCurrent()

      assertEquals(ids, model.order())
      val back = repository.current.single().parts[1]
      assertEquals(5.seconds to 25.seconds, back.from to back.to)
      assertTrue(repository.discardedParts.isEmpty())
    }

  @Test
  fun takeOff_oneAfterAnother_offersOneUndoForBothAndPutsThemBackWhereTheyWere() =
    test {
      val made = shelve(5)
      val ids = parts(made)
      val model = open(made)
      val events = eventsOf(model)

      model.takeOff(ids[1])
      runCurrent()
      model.takeOff(ids[3])
      runCurrent()
      val offered = events.takenOff()
      model.putBack()
      runCurrent()

      assertEquals(listOf(1, 2), offered.map { it.removed.size })
      assertEquals(ids, model.order())
      assertTrue(repository.discardedParts.isEmpty())
    }

  @Test
  fun discard_theOfferForBothTakenOff_discardsBoth() =
    test {
      val made = shelve(4)
      val model = open(made)
      val events = eventsOf(model)
      model.takeOff(made.parts[0].id)
      runCurrent()
      model.takeOff(made.parts[1].id)
      runCurrent()

      advanceTimeBy(TapeLimits.UndoWindow)
      runCurrent()

      assertEquals(events.takenOff().last().removed, repository.discardedParts)
    }

  @Test
  fun takeOff_afterTheFirstOfferWasDiscarded_startsANewOffer() =
    test {
      val made = shelve(4)
      val model = open(made)
      val events = eventsOf(model)
      model.takeOff(made.parts[0].id)
      runCurrent()
      advanceTimeBy(TapeLimits.UndoWindow)
      runCurrent()

      model.takeOff(made.parts[1].id)
      runCurrent()

      assertEquals(listOf(1, 1), events.takenOff().map { it.removed.size })
    }

  @Test
  fun takeOff_thenAReorder_leavesTheTakeOffToBeUndoneAndTheReorderToo() =
    test {
      val made = shelve(4)
      val ids = parts(made)
      val model = open(made)
      val events = eventsOf(model)

      model.takeOff(ids[1])
      runCurrent()
      model.move(ids[3], 0)
      runCurrent()
      model.undoMove()
      runCurrent()
      model.putBack()
      runCurrent()

      assertEquals(ids, model.order())
      assertTrue(repository.discardedParts.isEmpty())
    }

  @Test
  fun reorder_thenATakeOff_leavesTheReorderToBeUndoneAndTheTakeOffToo() =
    test {
      val made = shelve(4)
      val ids = parts(made)
      val model = open(made)
      val events = eventsOf(model)

      model.move(ids[3], 0)
      runCurrent()
      model.takeOff(ids[1])
      runCurrent()
      model.putBack()
      runCurrent()
      model.undoMove()
      runCurrent()

      assertEquals(ids, model.order())
      assertTrue(repository.discardedParts.isEmpty())
    }

  @Test
  fun putBack_aSecondTimeAfterTheOfferWasTakenUp_doesNothing() =
    test {
      val made = shelve(3)
      val model = open(made)
      val events = eventsOf(model)
      model.takeOff(made.parts[1].id)
      runCurrent()
      val removed = events.takenOff().single().removed
      model.putBack()
      runCurrent()

      model.putBack()
      runCurrent()

      assertEquals(parts(made), model.order())
      assertTrue(events.none { it is Event.NotPutBack })
      assertTrue(repository.discardedParts.isEmpty())
    }

  @Test
  fun discard_whenTheOfferLapses_discardsWhatWasKept() =
    test {
      val made = shelve(2)
      val model = open(made)
      val events = eventsOf(model)
      model.takeOff(made.parts[0].id)
      runCurrent()
      val removed = events.takenOff().single().removed

      advanceTimeBy(TapeLimits.UndoWindow)
      runCurrent()

      assertEquals(removed, repository.discardedParts)
    }

  @Test
  fun putBack_tapeRemovedMeanwhile_saysNothingAndDiscards() =
    test {
      val made = shelve(2)
      val model = open(made)
      val events = eventsOf(model)
      model.takeOff(made.parts[0].id)
      runCurrent()
      val removed = events.takenOff().single().removed
      repository.remove(made.id)
      runCurrent()

      model.putBack()
      runCurrent()

      assertTrue(events.none { it is Event.NotPutBack })
      assertEquals(removed, repository.discardedParts)
    }

  @Test
  fun putBack_videoIsOnTheTapeAgain_saysSoAndDiscards() =
    test {
      val made = shelve(3)
      val model = open(made)
      val events = eventsOf(model)
      model.takeOff(made.parts[1].id)
      runCurrent()
      val removed = events.takenOff().single().removed
      repository.addParts(made.id, listOf(NewPart(made.parts[1].video, 1.minutes, recordedAt = null)))
      runCurrent()

      model.putBack()
      runCurrent()

      assertEquals(
        listOf<Event>(Event.NotPutBack(Event.NotPutBack.Reason.AlreadyBack)),
        events.filterIsInstance<Event.NotPutBack>(),
      )
      assertEquals(removed, repository.discardedParts)
    }

  @Test
  fun putBack_tapeFilledMeanwhile_saysItIsFullAndDiscards() =
    test {
      val made = shelve(TapeLimits.MostVideos)
      val model = open(made)
      val events = eventsOf(model)
      model.takeOff(made.parts[3].id)
      runCurrent()
      val removed = events.takenOff().single().removed
      repository.addParts(made.id, listOf(NewPart(VideoRef.File("new.mp4"), 1.minutes, recordedAt = null)))

      model.putBack()
      runCurrent()

      assertEquals(
        listOf<Event>(Event.NotPutBack(Event.NotPutBack.Reason.TapeFull)),
        events.filterIsInstance<Event.NotPutBack>(),
      )
      assertEquals(removed, repository.discardedParts)
    }

  @Test
  fun discard_afterTheVideoWasPutBack_discardsNothing() =
    test {
      val made = shelve(3)
      val model = open(made)
      val events = eventsOf(model)
      model.takeOff(made.parts[1].id)
      runCurrent()
      val removed = events.takenOff().single().removed
      model.putBack()
      runCurrent()

      advanceTimeBy(TapeLimits.UndoWindow)
      runCurrent()

      assertTrue(repository.discardedParts.isEmpty())
    }

  @Test
  fun leave_videosTakenOffAndNotPutBack_discardsEach() =
    test {
      val made = shelve(4)
      val model = open(made)
      val events = eventsOf(model)
      model.takeOff(made.parts[0].id)
      runCurrent()
      model.takeOff(made.parts[1].id)
      runCurrent()

      leave(model)
      runCurrent()

      assertEquals(events.takenOff().last().removed, repository.discardedParts)
    }

  @Test
  fun leave_aVideoPutBackFirst_keepsIt() =
    test {
      val made = shelve(3)
      val model = open(made)
      val events = eventsOf(model)
      model.takeOff(made.parts[1].id)
      runCurrent()
      model.putBack()
      runCurrent()

      leave(model)
      runCurrent()

      assertTrue(repository.discardedParts.isEmpty())
      assertEquals(parts(made), model.order())
    }

  @Test
  fun putBack_severalThatDoNotFit_saysHowManyOnce() =
    test {
      val made = shelve(TapeLimits.MostVideos)
      val model = open(made)
      val events = eventsOf(model)
      model.takeOff(made.parts[0].id)
      runCurrent()
      model.takeOff(made.parts[1].id)
      runCurrent()
      val removed = events.takenOff().last().removed
      repository.addParts(
        made.id,
        listOf(VideoRef.File("n1.mp4"), VideoRef.File("n2.mp4")).map { NewPart(it, 1.minutes, recordedAt = null) },
      )

      model.putBack()
      runCurrent()

      assertEquals(
        listOf<Event>(Event.NotPutBack(Event.NotPutBack.Reason.TapeFull, count = 2)),
        events.filterIsInstance<Event.NotPutBack>(),
      )
    }

  @Test
  fun offers_theScreenIsMadeAnew_areStillInTheStateToBeTakenUp() =
    test {
      val made = shelve(4)
      val ids = parts(made)
      val model = open(made)
      model.takeOff(ids[1])
      runCurrent()
      model.move(ids[3], 0)
      runCurrent()

      // A rotation disposes the screen and keeps the Model, which is told nothing.
      advanceTimeBy(TapeLimits.UndoWindow - 1.seconds)
      runCurrent()
      val offers = model.state.value.offers
      model.undoMove()
      model.putBack()
      runCurrent()

      assertEquals(listOf(ids[1]), offers.takenOff.map { it.part.id })
      assertEquals(listOf(ids[0], ids[2], ids[3]), offers.moved)
      assertEquals(ids, model.order())
      assertTrue(repository.discardedParts.isEmpty())
    }

  @Test
  fun takeOff_theOfferRunsItsTime_discardsWhatWasKeptAndOffersNothing() =
    test {
      val made = shelve(3)
      val model = open(made)
      model.takeOff(made.parts[0].id)
      runCurrent()
      val removed = model.state.value.offers.takenOff

      advanceTimeBy(TapeLimits.UndoWindow)
      runCurrent()

      assertTrue(
        model.state.value.offers.takenOff
          .isEmpty(),
      )
      assertEquals(removed, repository.discardedParts)
    }

  @Test
  fun takeOff_aVideoWhoseCopyCouldNotBeMade_takesItsFailureWithItAndTriesAgainWhenPutBack() =
    test {
      val made = shelve(3)
      val failed = made.parts[1].id
      repository.setReady(made.id, failed, false)
      prepare.current.value =
        listOf(PreparingPart(PrepareBatch(1), made.id, failed, PrepareProgress.Failed(MediaError.NoSpace)))
      val model = open(made)

      model.takeOff(failed)
      runCurrent()
      assertEquals(listOf(failed), prepare.dismissed)
      assertEquals(listOf(made.parts[0].id, made.parts[2].id), model.order())
      model.putBack()
      runCurrent()

      assertEquals(listOf(failed), prepare.retried)
      assertEquals(parts(made), model.order())
    }

  @Test
  fun putBack_onAGuestsShelfThatFilledUpMeanwhile_saysTheShelfIsFullAndDiscards() =
    test {
      val made = shelve(GuestLimits.ShelfVideos)
      val model = open(made, FakeMembershipRepository(Standing()))
      val events = eventsOf(model)
      model.takeOff(made.parts[1].id)
      runCurrent()
      val removed = events.takenOff().single().removed
      repository.addParts(made.id, listOf(NewPart(VideoRef.File("added.mp4"), 1.minutes, recordedAt = null)))
      runCurrent()

      model.putBack()
      runCurrent()

      assertEquals(
        GuestLimits.ShelfVideos,
        repository.current
          .single()
          .parts.size,
      )
      assertEquals(
        listOf(Event.NotPutBack(Event.NotPutBack.Reason.ShelfFull)),
        events.filterIsInstance<Event.NotPutBack>(),
      )
      assertEquals(removed, repository.discardedParts)
    }

  @Test
  fun putBack_onAMembersShelfOverAGuestsLimit_putsTheVideoBack() =
    test {
      val made = shelve(GuestLimits.ShelfVideos + 2)
      val model = open(made)
      val events = eventsOf(model)
      model.takeOff(made.parts[1].id)
      runCurrent()

      model.putBack()
      runCurrent()

      assertEquals(
        GuestLimits.ShelfVideos + 2,
        repository.current
          .single()
          .parts.size,
      )
      assertTrue(events.none { it is Event.NotPutBack })
    }

  @Test
  fun putBack_onAShelfOverTheLimitAfterARefund_putsTheVideoBack() =
    test {
      val made = shelve(GuestLimits.ShelfVideos + 2)
      val model = open(made, FakeMembershipRepository(Standing()))
      val events = eventsOf(model)
      model.takeOff(made.parts[1].id)
      runCurrent()

      model.putBack()
      runCurrent()

      assertEquals(
        GuestLimits.ShelfVideos + 2,
        repository.current
          .single()
          .parts.size,
      )
      assertTrue(events.none { it is Event.NotPutBack })
    }
}
