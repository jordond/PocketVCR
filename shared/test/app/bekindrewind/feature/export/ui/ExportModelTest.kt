package app.bekindrewind.feature.export.ui

import androidx.compose.ui.unit.IntSize
import app.bekindrewind.core.domain.export.ExportState
import app.bekindrewind.core.domain.export.FakeExportSession
import app.bekindrewind.core.domain.settings.FakeSettingsRepository
import app.bekindrewind.core.domain.tape.FakeTapeRepository
import app.bekindrewind.core.domain.tape.TapeId
import app.bekindrewind.core.domain.tape.VideoInfo
import app.bekindrewind.core.domain.tape.VideoRef
import app.bekindrewind.core.platform.files.Destination
import app.bekindrewind.core.platform.files.FreeSpace
import app.bekindrewind.core.platform.files.SaveResult
import app.bekindrewind.core.platform.media.ExportQuality
import app.bekindrewind.core.platform.media.FakeTapeExporter
import app.bekindrewind.core.platform.media.FakeVideoProber
import app.bekindrewind.core.platform.media.ProbeOutcome
import app.bekindrewind.feature.export.ui.ExportModel.Event
import app.bekindrewind.feature.export.ui.ExportModel.Step
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

private val Video = VideoRef.File("holiday.mp4")

private fun playable(height: Int) =
  ProbeOutcome.Playable(
    VideoInfo(duration = 3.minutes, displaySize = IntSize(height * 16 / 9, height), frameRate = 30f),
  )

@OptIn(ExperimentalCoroutinesApi::class)
class ExportModelTest {
  private val dispatcher = StandardTestDispatcher()
  private val repository = FakeTapeRepository()
  private val prober = FakeVideoProber(playable(1080))
  private val exporter = FakeTapeExporter()
  private val session = FakeExportSession()
  private var free: Long? = null

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  private fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

  private suspend fun TestScope.model(tape: TapeId? = null): ExportModel {
    val id = tape ?: repository.add(Video, 3.minutes).id
    return ExportModel(repository, prober, FakeSettingsRepository(), exporter, FreeSpace { free }, session)
      .also {
        it.open(id)
        runCurrent()
      }
  }

  private fun TestScope.eventsOf(model: ExportModel): List<Event> {
    val events = mutableListOf<Event>()
    backgroundScope.launch { model.events.collect { events += it } }
    return events
  }

  private fun ExportModel.options(): Step.Options = assertIs<Step.Options>(state.value.step)

  @Test
  fun sourceIs720p_offers480And720Only() =
    test {
      prober.outcome = playable(720)

      val options = model().options()

      assertEquals(listOf(ExportQuality.P480, ExportQuality.P720), options.offered)
      assertEquals(ExportQuality.P720, options.quality)
    }

  @Test
  fun start_withTooLittleSpace_isDisabled() =
    test {
      exporter.estimate = 500_000_000L
      free = 100_000_000L

      val options = model().options()

      assertEquals(false, options.enoughSpace)
      assertEquals(false, options.canStart)
    }

  @Test
  fun start_withUnknownSpace_isEnabled() =
    test {
      exporter.estimate = 500_000_000L
      free = null

      val options = model().options()

      assertEquals(null, options.enoughSpace)
      assertTrue(options.canStart)
    }

  @Test
  fun back_duringProgress_doesNotCancel() =
    test {
      val model = model()
      val events = eventsOf(model)
      model.start()
      runCurrent()
      assertIs<Step.Progress>(model.state.value.step)

      model.back()
      runCurrent()

      assertEquals(0, session.cancels)
      assertEquals(0, session.discards)
      assertEquals(listOf<Event>(Event.Close), events)
    }

  @Test
  fun back_whenDone_discardsTheFile() =
    test {
      val model = model()
      val tape = model.state.value.tape!!
      session.current.value = ExportState.Finished(tape.id, VideoRef.File("out.mp4"), "holiday")
      runCurrent()
      assertIs<Step.Done>(model.state.value.step)

      model.back()

      assertEquals(1, session.discards)
    }

  @Test
  fun anotherTapeExporting_disablesStart() =
    test {
      session.current.value = ExportState.Running(TapeId("other"), fraction = 0.2f, remaining = null)

      val options = model().options()

      assertTrue(options.anotherTapeExporting)
      assertEquals(false, options.canStart)
    }

  @Test
  fun tapeThatIsGone_closesTheScreen() =
    test {
      val model = ExportModel(repository, prober, FakeSettingsRepository(), exporter, FreeSpace { free }, session)
      val events = eventsOf(model)

      model.open(TapeId("gone"))
      runCurrent()

      assertEquals(listOf<Event>(Event.Close), events)
    }

  @Test
  fun save_toGallery_reportsTheResult() =
    test {
      val model = model()
      val events = eventsOf(model)

      model.saved(Destination.Gallery, SaveResult.Saved)
      runCurrent()

      assertEquals(listOf<Event>(Event.Saved(Destination.Gallery, SaveResult.Saved)), events)
    }

  @Test
  fun back_whileASaveRuns_keepsTheFileUntilItReports() =
    test {
      val model = model()
      session.current.value =
        ExportState.Finished(
          model.state.value.tape!!
            .id,
          VideoRef.File("out.mp4"),
          "holiday",
        )
      runCurrent()
      model.save()

      model.back()
      assertEquals(0, session.discards)

      model.saved(Destination.Share, SaveResult.Saved)
      assertEquals(1, session.discards)
    }

  @Test
  fun quality_whenChanged_asksForANewEstimate() =
    test {
      val model = model()

      model.setQuality(ExportQuality.P480)
      runCurrent()

      assertEquals(ExportQuality.P480, exporter.estimates.last().quality)
    }
}
