package com.pocketvcr.feature.library.ui.shelf

import androidx.compose.ui.geometry.Rect
import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.model.export.ExportState
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.tape.LabelOrigin
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapeLimits
import com.pocketvcr.core.model.tape.runtime
import com.pocketvcr.core.model.tape.shelf.ShelfOrder
import com.pocketvcr.core.model.tape.shelf.ShelfView
import com.pocketvcr.core.platform.media.BlankImageBitmap
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.feature.library.ui.shelf.ShelfModel.Event
import com.pocketvcr.feature.library.ui.shelf.ShelfModel.Phase
import com.pocketvcr.feature.library.ui.shelf.components.PulledSpine
import com.pocketvcr.testing.collected
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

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
  fun shelf_aTapesLabelOriginChanges_showsTheNewPicture() =
    test {
      val tape = repository.addVideo(video, length)
      labels.picture = BlankImageBitmap()
      val model = model()
      val again = BlankImageBitmap()
      labels.picture = again

      repository.setLabelOrigin(tape.id, LabelOrigin(tape.parts.first().id, 5.seconds))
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
      model.load()
      runCurrent()

      assertEquals(Phase.Loaded, model.state.value.phase)
    }

  @Test
  fun add_aPlayableVideo_storesItWithItsLengthAndHoldsItForTheTaping() =
    test {
      val model = model()
      val events = collected(model.events)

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
      val events = collected(model.events)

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
  fun couldNotRead_putsUpTheDialogAndSendsTheReportAskedFor() =
    test {
      val model = model()
      val events = collected(model.events)

      model.couldNotRead()
      val failure = assertNotNull(model.state.value.cannotPlay).failure
      model.sendCannotPlay()
      runCurrent()

      assertEquals(MediaError.Unreadable, failure.error)
      assertEquals(listOf(failure), reporter.failures)
      assertEquals(listOf(failure), crashReports.sent)
      assertNull(model.state.value.cannotPlay)
      assertEquals(listOf<Event>(Event.ReportSent), events)
    }

  @Test
  fun add_unreadableVideo_addsNoTapeAndSaysSo() =
    test {
      prober.outcome = ProbeOutcome.Unplayable(MediaError.Unreadable)
      val model = model()
      val events = collected(model.events)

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
      val events = collected(model.events)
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
      val events = collected(model.events)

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
      val events = collected(model.events)
      model.openActions(removed.id)

      model.remove(removed.id)
      runCurrent()

      assertEquals(listOf(kept), model.state.value.tapes)
      assertNull(model.state.value.actionsFor)
      assertEquals(listOf(removed), model.state.value.removed)
      assertTrue(events.isEmpty())
    }

  @Test
  fun lapse_afterRemove_deletesWhatTheTapeKept() =
    test {
      val tape = repository.addVideo(video, length)
      val model = model()
      model.remove(tape.id)
      runCurrent()

      advanceTimeBy(TapeLimits.UndoWindow + 1.milliseconds)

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

  private fun guest() {
    membership.standing.value = Standing()
  }

  @Test
  fun arrival_anOrderOnHoldComesThrough_saysSo() =
    test {
      guest()
      val model = model()
      val events = collected(model.events)

      membership.arrive()
      runCurrent()

      assertEquals(listOf<Event>(Event.Arrived(StoreItem.Card)), events)
    }
}
