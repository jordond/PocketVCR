package app.bekindrewind.feature.library.ui

import androidx.compose.ui.unit.IntSize
import app.bekindrewind.core.domain.export.ExportState
import app.bekindrewind.core.domain.export.FakeExportSession
import app.bekindrewind.core.domain.settings.FakeSettingsRepository
import app.bekindrewind.core.domain.tape.FakeTapeRepository
import app.bekindrewind.core.domain.tape.ShelfOrder
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.core.domain.tape.VideoInfo
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.files.FakeVideoAccess
import app.bekindrewind.core.platform.media.BlankImageBitmap
import app.bekindrewind.core.platform.media.FakeLabelPictures
import app.bekindrewind.core.platform.media.FakeRecordedDateReader
import app.bekindrewind.core.platform.media.FakeVideoProber
import app.bekindrewind.core.platform.media.MediaError
import app.bekindrewind.core.platform.media.ProbeOutcome
import app.bekindrewind.feature.library.ui.ShelfModel.Event
import app.bekindrewind.feature.library.ui.ShelfModel.Phase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

private val Video = VideoRef.File("holiday.mp4")
private val OtherVideo = VideoRef.Uri("content://videos/2")
private val Length = 3.minutes
private val Playable =
  ProbeOutcome.Playable(VideoInfo(duration = Length, displaySize = IntSize(1920, 1080), frameRate = 30f))

@OptIn(ExperimentalCoroutinesApi::class)
class ShelfModelTest {
  private val dispatcher = StandardTestDispatcher()
  private val repository = FakeTapeRepository()
  private val prober = FakeVideoProber(Playable)
  private val labels = FakeLabelPictures()
  private val exports = FakeExportSession()
  private val access = FakeVideoAccess()
  private val settings = FakeSettingsRepository()
  private val reader = FakeRecordedDateReader()

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  private fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

  private fun TestScope.model(): ShelfModel =
    ShelfModel(repository, prober, labels, access, settings, exports, reader).also {
      runCurrent()
    }

  private fun TestScope.eventsOf(model: ShelfModel): List<Event> {
    val events = mutableListOf<Event>()
    backgroundScope.launch { model.events.collect { events += it } }
    return events
  }

  @Test
  fun shelf_withStoredTapes_showsThemNewestFirst() =
    test {
      val older = repository.add(Video, Length)
      val newer = repository.add(OtherVideo, Length)

      val model = model()

      assertEquals(Phase.Loaded, model.state.value.phase)
      assertEquals(listOf(newer, older), model.state.value.tapes)
    }

  @Test
  fun shelf_withStoredTapes_showsTheirPictures() =
    test {
      val picture = BlankImageBitmap()
      labels.picture = picture
      val tape = repository.add(Video, Length)

      val model = model()

      assertEquals(mapOf(tape.id to picture), model.state.value.pictures)
      assertEquals(listOf(tape.id), labels.made)
    }

  @Test
  fun shelf_withATapeThatHasNoPicture_showsItWithoutOne() =
    test {
      repository.add(Video, Length)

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
      val tape = repository.add(Video, Length)
      val model = model()

      model.remove(tape.id)
      runCurrent()
      model.restore(tape)
      runCurrent()

      assertEquals(listOf(tape.id), labels.made)
      assertTrue(labels.deleted.isEmpty())
      assertEquals(setOf(tape.id), model.state.value.pictures.keys)
    }

  @Test
  fun picture_thatCannotBeMade_isNotTriedAgainWhenTheShelfChanges() =
    test {
      val tape = repository.add(Video, Length)
      model()

      repository.rename(tape.id, "Holiday")
      runCurrent()

      assertEquals(listOf(tape.id), labels.made)
    }

  @Test
  fun export_running_isShownOnTheShelf() =
    test {
      val tape = repository.add(Video, Length)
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
  fun add_aPlayableVideo_storesItWithItsLengthAndPlaysIt() =
    test {
      val model = model()
      val events = eventsOf(model)

      model.add(Video)
      runCurrent()

      val tape =
        model.state.value.tapes
          .single()
      assertEquals(Video, tape.video)
      assertEquals(Length, tape.duration)
      assertNull(tape.name)
      assertEquals(listOf<Event>(Event.Play(tape.id)), events)
    }

  @Test
  fun add_aVideoWithARecordedDate_storesTheDateOnTheTape() =
    test {
      val recordedAt = Instant.parse("2019-07-04T10:30:00Z")
      reader.date = recordedAt
      val model = model()

      model.add(Video)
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

      model.add(Video)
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

      model.add(Video)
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
      val tape = repository.add(Video, Length)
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
      val first = repository.add(Video, Length)
      val second = repository.add(OtherVideo, Length)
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
  fun missing_tapeWhoseVideoIsGone_isMarked() =
    test {
      val gone = repository.add(Video, Length)
      repository.add(OtherVideo, Length)
      access.gone = setOf(Video)

      val model = model()

      assertEquals(setOf(gone.id), model.state.value.missing)
    }

  @Test
  fun rename_doesNotAskAgainWhichVideosAreMissing() =
    test {
      val tape = repository.add(Video, Length)
      val model = model()
      val asks = access.asked.size

      repository.rename(tape.id, "Holiday")
      runCurrent()

      assertEquals(
        "Holiday",
        model.state.value.tapes
          .single()
          .name,
      )
      assertEquals(asks, access.asked.size)
    }

  @Test
  fun resume_asksAgainWhichVideosAreMissing() =
    test {
      val tape = repository.add(Video, Length)
      val model = model()
      assertTrue(
        model.state.value.missing
          .isEmpty(),
      )
      access.gone = setOf(Video)

      model.resume()
      runCurrent()

      assertEquals(setOf(tape.id), model.state.value.missing)
    }

  @Test
  fun play_missingTape_asksInsteadOfPlaying() =
    test {
      val tape = repository.add(Video, Length)
      access.gone = setOf(Video)
      val model = model()
      val events = eventsOf(model)

      model.play(tape.id)
      runCurrent()

      assertTrue(events.isEmpty())
      assertEquals(tape, model.state.value.asking)
    }

  @Test
  fun missing_assetWithLimitedLibrary_isOutsideTheSelection() =
    test {
      val asset = VideoRef.Asset("A1")
      val tape = repository.add(asset, Length)
      access.gone = setOf(asset)
      access.limited = true
      val model = model()
      runCurrent()

      assertEquals(setOf(tape.id), model.state.value.outside)
    }

  @Test
  fun missing_assetWithFullLibrary_isNotOutsideTheSelection() =
    test {
      val asset = VideoRef.Asset("A1")
      val tape = repository.add(asset, Length)
      access.gone = setOf(asset)
      val model = model()
      runCurrent()

      assertEquals(setOf(tape.id), model.state.value.missing)
      assertEquals(emptySet(), model.state.value.outside)
    }

  @Test
  fun missing_keptCopyWithLimitedLibrary_isNotOutsideTheSelection() =
    test {
      val kept = VideoRef.Kept("copy.mov")
      val tape = repository.add(kept, Length)
      access.gone = setOf(kept)
      access.limited = true
      val model = model()
      runCurrent()

      assertEquals(setOf(tape.id), model.state.value.missing)
      assertEquals(emptySet(), model.state.value.outside)
    }

  @Test
  fun recheck_afterTheVideoIsAllowed_clearsMissingAndOutside() =
    test {
      val asset = VideoRef.Asset("A1")
      repository.add(asset, Length)
      access.gone = setOf(asset)
      access.limited = true
      val model = model()
      runCurrent()

      access.gone = emptySet()
      model.recheck()
      runCurrent()

      assertEquals(emptySet(), model.state.value.missing)
      assertEquals(emptySet(), model.state.value.outside)
    }

  @Test
  fun remove_missingTapeBeingAskedAbout_removesItAndStopsAsking() =
    test {
      val tape = repository.add(Video, Length)
      access.gone = setOf(Video)
      val model = model()
      val events = eventsOf(model)
      model.play(tape.id)

      model.remove(tape.id)
      runCurrent()

      assertNull(model.state.value.asking)
      assertEquals(listOf<Event>(Event.Removed(tape)), events)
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
      val tape = repository.add(Video, Length)
      val model = model()

      model.openActions(tape.id)

      assertEquals(tape, model.state.value.actionsFor)
    }

  @Test
  fun remove_takesTheTapeOffAtOnceAndOffersItBack() =
    test {
      val kept = repository.add(Video, Length)
      val removed = repository.add(OtherVideo, Length)
      val model = model()
      val events = eventsOf(model)
      model.openActions(removed.id)

      model.remove(removed.id)
      runCurrent()

      assertEquals(listOf(kept), model.state.value.tapes)
      assertNull(model.state.value.actionsFor)
      assertEquals(listOf<Event>(Event.Removed(removed)), events)
    }

  @Test
  fun discard_afterRemove_deletesWhatTheTapeKept() =
    test {
      val tape = repository.add(Video, Length)
      val model = model()
      model.remove(tape.id)
      runCurrent()

      model.discard(tape)
      runCurrent()

      assertEquals(listOf(tape), repository.discarded)
    }

  @Test
  fun shelf_whenItOpens_sweepsWhatRemovedTapesLeftBehind() =
    test {
      model()

      assertEquals(1, repository.sweeps)
    }

  @Test
  fun restore_afterRemove_putsTheTapeBackInItsPlace() =
    test {
      val older = repository.add(Video, Length)
      val newer = repository.add(OtherVideo, Length)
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
      val tape = repository.add(Video, Length)
      val model = model()
      model.openActions(tape.id)

      repository.remove(tape.id)
      runCurrent()

      assertNull(model.state.value.actionsFor)
    }
}
