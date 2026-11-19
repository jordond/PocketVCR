package com.pocketvcr.feature.library.ui

import androidx.compose.ui.geometry.Rect
import com.pocketvcr.core.domain.export.ExportState
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.membership.Gate
import com.pocketvcr.core.domain.membership.GuestLimits
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.core.domain.tape.FakeShelveVideo
import com.pocketvcr.core.domain.tape.LabelSource
import com.pocketvcr.core.domain.tape.NewPart
import com.pocketvcr.core.domain.tape.ShelfOrder
import com.pocketvcr.core.domain.tape.ShelfView
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.core.domain.tape.runtime
import com.pocketvcr.core.platform.media.BlankImageBitmap
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.feature.library.domain.DefaultLibraryWatch
import com.pocketvcr.feature.library.domain.DefaultTapeAvailability
import com.pocketvcr.feature.library.domain.DefaultTapeRemovals
import com.pocketvcr.feature.library.ui.ShelfModel.Event
import com.pocketvcr.feature.library.ui.ShelfModel.GuestCount
import com.pocketvcr.feature.library.ui.ShelfModel.Phase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
internal class ShelfModelTest : ShelfModelTestBase() {
  @Test
  fun shelf_withStoredTapes_showsThemNewestFirst() =
    test {
      val older = repository.addVideo(video, length)
      val newer = repository.addVideo(otherVideo, length)

      val model = model()

      assertEquals(Phase.Loaded, model.state.value.phase)
      assertEquals(listOf(newer, older), model.state.value.tapes)
    }

  @Test
  fun shelf_aTapesLabelSourceChanges_showsTheNewPicture() =
    test {
      val tape = repository.addVideo(video, length)
      labels.picture = BlankImageBitmap()
      val model = model()
      val again = BlankImageBitmap()
      labels.picture = again

      repository.setLabelSource(tape.id, LabelSource(tape.parts.first().id, 5.seconds))
      runCurrent()

      assertEquals(mapOf(tape.id to again), model.state.value.pictures)
    }

  @Test
  fun shelf_withStoredTapes_showsTheirPictures() =
    test {
      val picture = BlankImageBitmap()
      labels.picture = picture
      val tape = repository.addVideo(video, length)

      val model = model()

      assertEquals(mapOf(tape.id to picture), model.state.value.pictures)
      assertEquals(listOf(tape.id), labels.made)
    }

  @Test
  fun shelf_withATapeThatHasNoPicture_showsItWithoutOne() =
    test {
      repository.addVideo(video, length)

      val model = model()

      assertEquals(1, model.state.value.tapes.size)
      assertTrue(
        model.state.value.pictures
          .isEmpty(),
      )
    }

  @Test
  fun restore_afterRemove_keepsThePictureItHad() =
    test {
      labels.picture = BlankImageBitmap()
      val tape = repository.addVideo(video, length)
      val model = model()

      model.remove(tape.id)
      runCurrent()
      model.restore(tape)
      runCurrent()

      assertEquals(listOf(tape.id), labels.made)
      assertEquals(setOf(tape.id), model.state.value.pictures.keys)
    }

  @Test
  fun picture_thatCannotBeMade_isNotTriedAgainWhenTheShelfChanges() =
    test {
      val tape = repository.addVideo(video, length)
      model()

      repository.rename(tape.id, "Holiday")
      runCurrent()

      assertEquals(listOf(tape.id), labels.made)
    }

  @Test
  fun export_running_isShownOnTheShelf() =
    test {
      val tape = repository.addVideo(video, length)
      val model = model()

      exports.current.value = ExportState.Running(tape.id, fraction = 0.25f, remaining = null)
      runCurrent()

      assertEquals(
        0.25f,
        model.state.value.export
          ?.fraction,
      )

      exports.current.value = ExportState.Idle
      runCurrent()

      assertNull(model.state.value.export)
    }

  @Test
  fun shelf_thatLoadsAtOnce_neverShowsTheSpinner() =
    test {
      val model = model()

      advanceTimeBy(ShelfModel.SpinnerDelay + 1.milliseconds)

      assertFalse(model.state.value.spinner)
    }

  @Test
  fun shelf_thatCannotBeRead_hasFailedAndLoadsOnRetry() =
    test {
      repository.failure = IllegalStateException("disk")
      val model = model()
      assertEquals(Phase.Failed, model.state.value.phase)

      repository.failure = null
      model.retry()
      runCurrent()

      assertEquals(Phase.Loaded, model.state.value.phase)
    }

  @Test
  fun add_aPlayableVideo_storesItWithItsLengthAndHoldsItForTheTaping() =
    test {
      val model = model()
      val events = eventsOf(model)

      model.add(video)
      runCurrent()

      val tape =
        model.state.value.tapes
          .single()
      assertEquals(listOf(video), tape.parts.map { it.video })
      assertEquals(length, tape.parts.runtime())
      assertNull(tape.name)
      assertEquals(ShelfModel.Incoming(tape.id, ready = true), model.state.value.incoming)
      assertTrue(events.isEmpty())
    }

  @Test
  fun browse_videoAlreadyATape_playsItAsFromShelf() =
    test {
      val tape = repository.addVideo(video, length)
      val model = model()
      val events = eventsOf(model)

      model.add(video)
      runCurrent()

      assertEquals(listOf<Event>(Event.Play(tape.id)), events)
      assertEquals(1, repository.current.size)
    }

  @Test
  fun add_aVideoWithARecordedDate_storesTheDateOnTheTape() =
    test {
      val recordedAt = Instant.parse("2019-07-04T10:30:00Z")
      reader.date = recordedAt
      val model = model()

      model.add(video)
      runCurrent()

      assertEquals(
        recordedAt,
        model.state.value.tapes
          .single()
          .recordedAt,
      )
    }

  @Test
  fun add_theReaderThrows_stillAddsTheTapeWithNoDate() =
    test {
      reader.failure = IllegalStateException("unreadable")
      val model = model()

      model.add(video)
      runCurrent()

      assertNull(
        model.state.value.tapes
          .single()
          .recordedAt,
      )
    }

  @Test
  fun add_unreadableVideo_addsNoTapeAndSaysSo() =
    test {
      prober.outcome = ProbeOutcome.Unplayable(MediaError.Unreadable)
      val model = model()
      val events = eventsOf(model)

      model.add(video)
      runCurrent()

      assertTrue(
        model.state.value.tapes
          .isEmpty(),
      )
      assertEquals(listOf<Event>(Event.Unreadable), events)
    }

  @Test
  fun play_aTapeOnTheShelf_playsItsVideoAndClosesItsActions() =
    test {
      val tape = repository.addVideo(video, length)
      val model = model()
      val events = eventsOf(model)
      model.openActions(tape.id)

      model.play(tape.id)
      runCurrent()

      assertEquals(listOf<Event>(Event.Play(tape.id)), events)
      assertNull(model.state.value.actionsFor)
    }

  @Test
  fun order_changed_isStoredAndResortsTheShelf() =
    test {
      val first = repository.addVideo(video, length)
      val second = repository.addVideo(otherVideo, length)
      repository.rename(first.id, "Alps")
      val model = model()
      assertEquals(
        listOf(second.id, first.id),
        model.state.value.tapes
          .map { it.id },
      )

      model.setOrder(ShelfOrder.Name)
      runCurrent()

      assertEquals(ShelfOrder.Name, settings.settings.value.shelfOrder)
      assertEquals(ShelfOrder.Name, model.state.value.order)
      assertEquals(
        listOf(first.id, second.id),
        model.state.value.tapes
          .map { it.id },
      )
    }

  @Test
  fun view_byDefault_isSleeves() =
    test {
      val model = model()

      assertEquals(ShelfView.Sleeves, model.state.value.view)
    }

  @Test
  fun view_changed_isStoredAndShown() =
    test {
      val model = model()

      model.setView(ShelfView.Shelf)
      runCurrent()

      assertEquals(ShelfView.Shelf, settings.settings.value.shelfView)
      assertEquals(ShelfView.Shelf, model.state.value.view)
    }

  @Test
  fun view_changedOnAnEmptyShelf_isStored() =
    test {
      val model = model()
      runCurrent()
      assertTrue(
        model.state.value.tapes
          .isEmpty(),
      )

      model.setView(ShelfView.Grid)
      runCurrent()

      assertEquals(ShelfView.Grid, settings.settings.value.shelfView)
      assertEquals(ShelfView.Grid, model.state.value.view)
    }

  @Test
  fun view_storedBefore_isShownOnTheNextShelf() =
    test {
      settings.update { it.copy(shelfView = ShelfView.Grid) }

      val model = model()

      assertEquals(ShelfView.Grid, model.state.value.view)
    }

  @Test
  fun pull_takesTheTapeIntoTheHand_andPutBackReturnsIt() =
    test {
      val tape = repository.addVideo(video, length)
      val model = model()
      val spine = Rect(10f, 20f, 46f, 188f)

      model.pull(tape.id, spine)
      assertEquals(PulledSpine(tape.id, spine), model.state.value.pulled)

      model.putBack()
      assertNull(model.state.value.pulled)
    }

  @Test
  fun play_theTapeInHand_keepsItInHandAtRest() =
    test {
      val tape = repository.addVideo(video, length)
      val model = model()
      model.pull(tape.id, Rect(10f, 20f, 46f, 188f))

      model.play(tape.id)
      runCurrent()

      assertEquals(
        true,
        model.state.value.pulled
          ?.settled,
      )
    }

  @Test
  fun view_changed_putsTheTapeInHandBack() =
    test {
      val tape = repository.addVideo(video, length)
      val model = model()
      model.pull(tape.id, Rect(10f, 20f, 46f, 188f))

      model.setView(ShelfView.Grid)

      assertNull(model.state.value.pulled)
    }

  @Test
  fun play_aTapeThatIsNotOnTheShelf_doesNothing() =
    test {
      val model = model()
      val events = eventsOf(model)

      model.play(TapeId("gone"))
      runCurrent()

      assertTrue(events.isEmpty())
    }

  @Test
  fun openActions_forATape_showsThatTape() =
    test {
      val tape = repository.addVideo(video, length)
      val model = model()

      model.openActions(tape.id)

      assertEquals(tape, model.state.value.actionsFor)
    }

  @Test
  fun remove_takesTheTapeOffAtOnceAndOffersItBack() =
    test {
      val kept = repository.addVideo(video, length)
      val removed = repository.addVideo(otherVideo, length)
      val model = model()
      val events = eventsOf(model)
      model.openActions(removed.id)

      model.remove(removed.id)
      runCurrent()

      assertEquals(listOf(kept), model.state.value.tapes)
      assertNull(model.state.value.actionsFor)
      assertEquals(listOf(removed), model.state.value.removed)
      assertTrue(events.isEmpty())
    }

  @Test
  fun discard_afterRemove_deletesWhatTheTapeKept() =
    test {
      val tape = repository.addVideo(video, length)
      val model = model()
      model.remove(tape.id)
      runCurrent()

      model.discard(tape)
      runCurrent()

      assertEquals(listOf(tape), repository.discarded)
    }

  @Test
  fun restore_afterRemove_putsTheTapeBackInItsPlace() =
    test {
      val older = repository.addVideo(video, length)
      val newer = repository.addVideo(otherVideo, length)
      val model = model()
      model.remove(older.id)
      runCurrent()

      model.restore(older)
      runCurrent()

      assertEquals(listOf(newer, older), model.state.value.tapes)
    }

  @Test
  fun actions_forATapeRemovedElsewhere_close() =
    test {
      val tape = repository.addVideo(video, length)
      val model = model()
      model.openActions(tape.id)

      repository.remove(tape.id)
      runCurrent()

      assertNull(model.state.value.actionsFor)
    }

  private suspend fun shelve(count: Int) = repeat(count) { repository.addVideo(VideoRef.File("tape-$it.mp4"), length) }

  private fun guest() {
    membership.standing.value = Standing()
  }

  @Test
  fun guestCount_guestBelowFourTapes_isNotShown() =
    test {
      guest()
      shelve(GuestCount.ShownFrom - 1)

      assertNull(model().state.value.guestCount)
    }

  @Test
  fun guestCount_guestFromTheFourthTape_isShownAsItIs() =
    test {
      guest()
      shelve(GuestCount.ShownFrom)

      val state = model().state.value

      assertEquals(GuestCount(GuestCount.ShownFrom, GuestLimits.ShelfVideos), state.guestCount)
      assertFalse(state.full)
    }

  @Test
  fun guestCount_guestOverTheLimitAfterARefund_readsAsItIs() =
    test {
      guest()
      shelve(9)

      val state = model().state.value

      assertEquals(GuestCount(9, GuestLimits.ShelfVideos), state.guestCount)
      assertEquals(9, state.tapes.size)
      assertTrue(state.full)
    }

  @Test
  fun guestCount_member_isNotShown() =
    test {
      shelve(9)

      val state = model().state.value

      assertNull(state.guestCount)
      assertFalse(state.full)
    }

  @Test
  fun guestCount_whereNothingIsSold_isNotShown() =
    test {
      val closed = FakeMembershipRepository(storeOpen = false)
      shelve(5)

      val model =
        ShelfModel(
          repository,
          FakeShelveVideo(addTape),
          labels,
          DefaultTapeAvailability(access),
          settings,
          exports,
          DefaultLibraryWatch(library),
          closed,
          prepare,
          notices,
          DefaultTapeRemovals(repository, backgroundScope),
        ).also { runCurrent() }

      assertNull(model.state.value.guestCount)
    }

  @Test
  fun beginAddVideo_guestWithAFullShelf_opensTheGateAndAsksForNothing() =
    test {
      guest()
      shelve(GuestLimits.ShelfVideos)
      val model = model()
      val events = eventsOf(model)

      assertFalse(model.beginAddVideo())
      runCurrent()

      assertEquals(listOf<Event>(Event.OpenGate(Gate.Shelf)), events)
    }

  @Test
  fun beginAddVideo_guestWithOneTapeHoldingSixVideos_opensTheGate() =
    test {
      guest()
      val tape = repository.addVideo(VideoRef.File("tape-0.mp4"), length)
      repository.addParts(
        tape.id,
        (1 until GuestLimits.ShelfVideos).map { NewPart(VideoRef.File("tape-$it.mp4"), length, null) },
      )
      val model = model()
      val events = eventsOf(model)

      assertFalse(model.beginAddVideo())
      runCurrent()

      assertTrue(model.state.value.full)
      assertEquals(listOf<Event>(Event.OpenGate(Gate.Shelf)), events)
    }

  @Test
  fun beginAddVideo_guestWithRoom_mayAsk() =
    test {
      guest()
      shelve(GuestLimits.ShelfVideos - 1)

      assertTrue(model().beginAddVideo())
    }

  @Test
  fun beginAddVideo_afterJoiningWhileTheShelfIsOpen_mayAsk() =
    test {
      guest()
      shelve(GuestLimits.ShelfVideos)
      val model = model()

      membership.standing.value = Standing(hasCard = true)
      runCurrent()

      assertFalse(model.state.value.full)
      assertTrue(model.beginAddVideo())
    }

  @Test
  fun add_guestWithAFullShelf_opensTheGateAndAddsNoTape() =
    test {
      guest()
      shelve(GuestLimits.ShelfVideos)
      val model = model()
      val events = eventsOf(model)

      model.add(video)
      runCurrent()

      assertEquals(listOf<Event>(Event.OpenGate(Gate.Shelf)), events)
      assertEquals(GuestLimits.ShelfVideos, repository.current.size)
      assertNull(model.state.value.incoming)
    }

  @Test
  fun arrival_anOrderOnHoldComesThrough_saysSo() =
    test {
      guest()
      val model = model()
      val events = eventsOf(model)

      membership.arrive()
      runCurrent()

      assertEquals(listOf<Event>(Event.Arrived(StoreItem.Card)), events)
    }
}
