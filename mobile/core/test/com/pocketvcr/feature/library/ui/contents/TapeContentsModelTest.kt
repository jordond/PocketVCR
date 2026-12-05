package com.pocketvcr.feature.library.ui.contents

import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.membership.Gate
import com.pocketvcr.core.model.membership.GuestLimits
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapeLimits
import com.pocketvcr.core.model.tape.prepare.PrepareBatch
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.model.tape.prepare.PreparingPart
import com.pocketvcr.core.model.tape.tape
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.feature.library.ui.contents.TapeContentsModel.Event
import com.pocketvcr.testing.collected
import com.pocketvcr.ui.contents.RowKind
import com.pocketvcr.ui.contents.RowNote
import com.pocketvcr.ui.contents.RowTag
import com.pocketvcr.ui.contents.noteKinds
import com.pocketvcr.ui.contents.tagKind
import com.pocketvcr.ui.sleeve.SleeveBlock
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

internal class TapeContentsModelTest : TapeContentsModelTestBase() {
  @Test
  fun rows_plainTape_numbersAndStartsFollowTheOrder() =
    test {
      val made = shelve(3)

      val rows = open(made).state.value.rows

      assertEquals(listOf(1, 2, 3), rows.map { it.number })
      assertEquals(listOf(0.seconds, 1.minutes, 2.minutes), rows.map { it.start })
      assertTrue(rows.all { it.kind == RowKind.Plays && !it.trimmed && !it.unfit })
    }

  @Test
  fun rows_trimmedVideo_saysThePartAndTheWholeVideo() =
    test {
      val made = shelve(3)
      repository.setTrim(made.id, made.parts[1].id, 10.seconds, 22.seconds)

      val row = open(made).state.value.rows[1]

      assertTrue(row.trimmed)
      assertEquals(12.seconds, row.length)
      assertEquals(1.minutes, row.sourceLength)
    }

  @Test
  fun rows_trimThatNoLongerFits_isUnfit() =
    test {
      val made = shelve(2)
      repository.setTrim(made.id, made.parts[0].id, 10.seconds, 50.seconds)
      fit.outcome = { mapOf(made.parts[0].id to 30.seconds) }

      val rows = open(made).state.value.rows

      assertTrue(rows[0].unfit)
      assertEquals(20.seconds, rows[0].length)
      assertFalse(rows[1].unfit)
    }

  @Test
  fun rows_videoBeingMadeReady_hasNoNumberAndSaysHowFarItHasGot() =
    test {
      val made = shelve(4)
      val copying = made.parts[2].id
      val waiting = made.parts[3].id
      repository.setReady(made.id, copying, false)
      repository.setReady(made.id, waiting, false)
      prepare.current.value =
        listOf(
          PreparingPart(PrepareBatch(1), made.id, copying, PrepareProgress.Copying(0.4f)),
          PreparingPart(PrepareBatch(1), made.id, waiting, PrepareProgress.Waiting),
        )

      val state = open(made).state.value

      assertEquals(listOf(1, 2, null, null), state.rows.map { it.number })
      assertEquals(
        listOf(RowKind.Plays, RowKind.Plays, RowKind.Preparing, RowKind.Preparing),
        state.rows.map { it.kind },
      )
      assertEquals(0.4f, state.rows[2].progress)
      assertNull(state.rows[3].progress)
      assertFalse(state.rows[2].canTrim)
      assertEquals(TapeContentsModel.BandEnd.Ready(2, 4), state.band)
    }

  @Test
  fun rows_videoThatWasStopped_saysSoOffersToTryAgainAndIsNotCountedReadyOrNotAdded() =
    test {
      val made = shelve(3)
      val stopped = made.parts[0].id
      prepare.current.value = listOf(PreparingPart(PrepareBatch(1), made.id, stopped, PrepareProgress.Stopped))

      val state = open(made).state.value

      assertEquals(listOf(RowKind.Stopped, RowKind.Plays, RowKind.Plays), state.rows.map { it.kind })
      assertEquals(listOf(RowNote.Stopped), state.rows[0].noteKinds(only = false))
      assertEquals(RowTag.Stopped, state.rows[0].tagKind)
      assertTrue(state.rows[0].canRetry)
      assertEquals(listOf<Int?>(null, 1, 2), state.rows.map { it.number })
      assertEquals(listOf(null, Duration.ZERO, 1.minutes), state.rows.map { it.start })
      assertEquals(TapeContentsModel.BandEnd.Ready(2, 3), state.band)
      assertEquals(2, state.summary?.ready)
      assertEquals(0, state.summary?.notAdded)
      assertEquals(
        SleeveBlock.State.NotReady,
        state.summary
          ?.blocks
          ?.first()
          ?.state,
      )
    }

  @Test
  fun rows_videoMarkedReadyWhoseCopyIsBeingMade_saysHowFarItHasGotAndIsNotCountedReady() =
    test {
      val made = shelve(3)
      val copying = made.parts[0].id
      val waiting = made.parts[1].id
      prepare.current.value =
        listOf(
          PreparingPart(PrepareBatch(1), made.id, copying, PrepareProgress.Copying(0.4f)),
          PreparingPart(PrepareBatch(1), made.id, waiting, PrepareProgress.Waiting),
          PreparingPart(PrepareBatch(1), made.id, made.parts[2].id, PrepareProgress.Ready),
        )

      val state = open(made).state.value

      assertEquals(listOf(RowKind.Preparing, RowKind.Preparing, RowKind.Plays), state.rows.map { it.kind })
      assertEquals(0.4f, state.rows[0].progress)
      assertEquals(listOf(RowNote.Waiting), state.rows[1].noteKinds(only = false))
      assertEquals(TapeContentsModel.BandEnd.Ready(1, 3), state.band)
      assertEquals(1, state.summary?.ready)
    }

  @Test
  fun band_tapeOfOneWhoseCopyIsBeingMade_saysItsLengthNotACount() =
    test {
      val made = shelve(1)
      prepare.current.value =
        listOf(PreparingPart(PrepareBatch(1), made.id, made.parts.single().id, PrepareProgress.Copying(0.4f)))

      val state = open(made).state.value

      assertEquals(TapeContentsModel.BandEnd.Length(1.minutes), state.band)
    }

  @Test
  fun rows_videoThatFailedAndWasLeftOff_isLastWithNoNumber() =
    test {
      val made = shelve(2)
      val failed = PartId("left-off")
      prepare.current.value =
        listOf(PreparingPart(PrepareBatch(1), made.id, failed, PrepareProgress.Failed(MediaError.Unknown("x"))))

      val rows = open(made).state.value.rows

      assertEquals(listOf(made.parts[0].id, made.parts[1].id, failed), rows.map { it.id })
      assertEquals(RowKind.Failed, rows.last().kind)
      assertNull(rows.last().number)
    }

  @Test
  fun rows_videoOnTheTapeWhoseCopyCouldNotBeMade_isNotSaidToBeLeftOffAndCanBeTriedAgainOrTakenOff() =
    test {
      val made = shelve(2)
      val failed = made.parts[1].id
      repository.setReady(made.id, failed, false)
      prepare.current.value =
        listOf(PreparingPart(PrepareBatch(1), made.id, failed, PrepareProgress.Failed(MediaError.NoSpace)))

      val rows = open(repository.current.single()).state.value.rows

      assertEquals(listOf(RowKind.Plays, RowKind.Uncopied), rows.map { it.kind })
      assertEquals(RowTag.Uncopied, rows.last().tagKind)
      assertEquals(listOf(RowNote.Uncopied), rows.last().noteKinds(only = false))
      assertNull(rows.last().number)
    }

  @Test
  fun rows_goneVideoWhoseCopyCouldNotBeMade_isMissingAndNotOneToTryAgain() =
    test {
      val made = shelve(2)
      val failed = made.parts[1]
      repository.setReady(made.id, failed.id, false)
      access.gone = setOf(failed.video)
      prepare.current.value =
        listOf(PreparingPart(PrepareBatch(1), made.id, failed.id, PrepareProgress.Failed(MediaError.Unreadable)))

      val rows = open(repository.current.single()).state.value.rows

      assertEquals(listOf(RowKind.Plays, RowKind.Gone), rows.map { it.kind })
      assertEquals(RowTag.Missing, rows.last().tagKind)
    }

  @Test
  fun takeOff_goneVideoWhoseCopyCouldNotBeMade_takesItsFailureWithIt() =
    test {
      val made = shelve(2)
      val failed = made.parts[1]
      repository.setReady(made.id, failed.id, false)
      access.gone = setOf(failed.video)
      prepare.current.value =
        listOf(PreparingPart(PrepareBatch(1), made.id, failed.id, PrepareProgress.Failed(MediaError.Unreadable)))
      val model = open(repository.current.single())

      model.takeOff(failed.id)
      runCurrent()

      assertEquals(listOf(failed.id), prepare.dismissed)
      assertEquals(
        listOf(RowKind.Plays),
        model.state.value.rows
          .map { it.kind },
      )
    }

  @Test
  fun retry_aVideoOnTheTapeWhoseCopyCouldNotBeMade_queuesItsCopyAgainAndTheRowWaits() =
    test {
      val made = shelve(2)
      val failed = made.parts[1].id
      repository.setReady(made.id, failed, false)
      prepare.current.value =
        listOf(PreparingPart(PrepareBatch(1), made.id, failed, PrepareProgress.Failed(MediaError.NoSpace)))
      val model = open(repository.current.single())

      model.retry(failed)
      runCurrent()

      assertEquals(listOf(failed), prepare.retried)
      assertTrue(prepare.dismissed.isEmpty())
      assertEquals(
        RowKind.Preparing,
        model.state.value.rows
          .last()
          .kind,
      )
    }

  @Test
  fun dismiss_aFailedRow_dismissesItsEntryAndTheRowGoes() =
    test {
      val made = shelve(2)
      val failed = PartId("left-off")
      prepare.current.value =
        listOf(PreparingPart(PrepareBatch(1), made.id, failed, PrepareProgress.Failed(MediaError.Unknown("x"))))
      val model = open(made)

      model.dismiss(failed)
      runCurrent()

      assertEquals(listOf(failed), prepare.dismissed)
      assertEquals(2, model.state.value.rows.size)
    }

  @Test
  fun rows_goneVideo_hasNoNumberAndTheOthersCloseUp() =
    test {
      val made = shelve(3)
      access.gone = setOf(made.parts[1].video)

      val state = open(made).state.value

      assertEquals(listOf(1, null, 2), state.rows.map { it.number })
      assertEquals(RowKind.Gone, state.rows[1].kind)
      assertEquals(listOf(0.seconds, null, 1.minutes), state.rows.map { it.start })
      assertFalse(state.rows[1].outside)
    }

  @Test
  fun rows_goneVideoOutsideALimitedSelection_saysSo() =
    test {
      val asset = VideoRef.Asset("asset-1")
      val photos = tape(asset, VideoRef.File("other.mp4"), id = "photos")
      repository.restore(photos)
      access.limited = true
      access.gone = setOf(asset)

      val rows = open(photos).state.value.rows

      assertTrue(rows[0].outside)
      assertFalse(rows[1].outside)
    }

  @Test
  fun state_everyVideoGone_isAllGoneAndTheBandSaysSo() =
    test {
      val made = shelve(3)
      access.gone = made.parts.map { it.video }.toSet()

      val state = open(made).state.value

      assertTrue(state.allGone)
      assertEquals(TapeContentsModel.BandEnd.AllMissing, state.band)
      assertTrue(state.rows.all { it.kind == RowKind.Gone })
    }

  @Test
  fun state_tapeWithRunningTime_bandCountsOnlyWhatPlays() =
    test {
      val made = shelve(3)
      access.gone = setOf(made.parts[0].video)

      val state = open(made).state.value

      assertEquals(TapeContentsModel.BandEnd.Length(2.minutes), state.band)
      assertEquals(3, state.videos)
    }

  @Test
  fun note_tapeAtTheMost_saysItIsFullAndAddingDoesNothing() =
    test {
      val made = shelve(TapeLimits.MostVideos)
      val model = open(made)
      val events = eventsOf(model)

      model.addVideos()
      runCurrent()

      assertEquals(TapeContentsModel.Note.TapeFull(TapeLimits.MostVideos), model.state.value.note)
      assertTrue(events.isEmpty())
    }

  @Test
  fun note_guestWhoseShelfIsFull_opensTheGateOnAdd() =
    test {
      val made = shelve(GuestLimits.ShelfVideos)
      val model = open(made, FakeMembershipRepository(Standing()))
      val events = eventsOf(model)

      model.addVideos()
      runCurrent()

      assertEquals(
        TapeContentsModel.Note.GuestFull(GuestLimits.ShelfVideos, GuestLimits.ShelfVideos),
        model.state.value.note,
      )
      assertEquals(listOf<Event>(Event.OpenGate(Gate.Shelf)), events)
    }

  @Test
  fun note_guestOverTheLimitAfterARefund_countsEveryTapeAndStillAllowsReordering() =
    test {
      val made = shelve(6, "a")
      shelve(3, "b")
      val model = open(made, FakeMembershipRepository(Standing()))

      model.move(made.parts[0].id, 1)
      runCurrent()

      assertEquals(TapeContentsModel.Note.OverLimit(9, GuestLimits.ShelfVideos), model.state.value.note)
      assertEquals(
        made.parts[1].id,
        repository.current
          .first { it.id == made.id }
          .parts[0]
          .id,
      )
    }

  @Test
  fun room_member_isWhatTheTapeStillHolds() =
    test {
      val model = open(shelve(3))

      assertEquals(TapeLimits.MostVideos - 3, model.state.value.room)
    }

  @Test
  fun room_guest_isTheSmallerOfTheTapesRoomAndTheShelfs() =
    test {
      val made = shelve(2, "a")
      shelve(1, "b")
      val model = open(made, FakeMembershipRepository(Standing()))

      assertEquals(GuestLimits.ShelfVideos - 3, model.state.value.room)
    }

  @Test
  fun room_nothingMoreFits_isNone() =
    test {
      val full = open(shelve(TapeLimits.MostVideos, "a"))
      val over = open(shelve(GuestLimits.ShelfVideos, "b"), FakeMembershipRepository(Standing()))

      assertEquals(0, full.state.value.room)
      assertEquals(0, over.state.value.room)
    }

  @Test
  fun note_member_hasNone() =
    test {
      val made = shelve(8)
      shelve(9, "b")

      assertNull(open(made).state.value.note)
    }

  @Test
  fun addVideos_roomOnTheTape_opensTheGridForIt() =
    test {
      val made = shelve(3)
      val model = open(made)
      val events = eventsOf(model)

      model.addVideos()
      runCurrent()

      assertEquals(listOf<Event>(Event.AddVideos(made.id)), events)
    }

  @Test
  fun state_videoReadyButGoneAndOneStillBeingMade_bandAndSleeveCountTheSameReady() =
    test {
      val made = shelve(5)
      val waiting = made.parts[4].id
      repository.setReady(made.id, waiting, false)
      access.gone = setOf(made.parts[1].video)
      prepare.current.value =
        listOf(PreparingPart(PrepareBatch(1), made.id, waiting, PrepareProgress.Copying(0.5f)))

      val state = open(made).state.value

      assertEquals(TapeContentsModel.BandEnd.Ready(3, 5), state.band)
      assertEquals(3, state.summary?.ready)
    }

  @Test
  fun openGate_requestsTheSheetForThatGate() =
    test {
      val model = open(shelve(1))
      val requested = collected(gates.requests.map { listOf(it.gate) })

      model.openGate(Gate.Shelf)
      runCurrent()

      assertEquals(listOf(Gate.Shelf), requested)
    }
}
