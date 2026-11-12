package app.bekindrewind.feature.library.ui

import androidx.compose.ui.unit.IntSize
import app.bekindrewind.core.domain.tape.FakeTapeRepository
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.core.domain.tape.VideoInfo
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.media.BlankImageBitmap
import app.bekindrewind.core.platform.media.FakeLabelPictures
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

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  private fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

  private fun TestScope.model(): ShelfModel = ShelfModel(repository, prober, labels).also { runCurrent() }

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
      assertEquals(listOf<Event>(Event.Play(Video)), events)
    }

  @Test
  fun add_aVideoThatCannotBeRead_keepsItOffTheShelfAndStillOpensThePlayer() =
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
      assertEquals(listOf<Event>(Event.Play(Video)), events)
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

      assertEquals(listOf<Event>(Event.Play(Video)), events)
      assertNull(model.state.value.actionsFor)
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
