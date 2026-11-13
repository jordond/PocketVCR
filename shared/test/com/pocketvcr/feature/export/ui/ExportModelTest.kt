package com.pocketvcr.feature.export.ui

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.export.ExportState
import com.pocketvcr.core.domain.export.FakeExportSession
import com.pocketvcr.core.domain.settings.FakeSettingsRepository
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.files.Destination
import com.pocketvcr.core.platform.files.FreeSpace
import com.pocketvcr.core.platform.files.SaveResult
import com.pocketvcr.core.platform.media.BlankImageBitmap
import com.pocketvcr.core.platform.media.ExportQuality
import com.pocketvcr.core.platform.media.FakeExportPreviewer
import com.pocketvcr.core.platform.media.FakeTapeExporter
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.FakeVideoThumbnailer
import com.pocketvcr.core.platform.media.OnScreenText
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.Thumbnail
import com.pocketvcr.core.platform.media.ThumbnailOutcome
import com.pocketvcr.feature.export.ui.ExportModel.Event
import com.pocketvcr.feature.export.ui.ExportModel.Step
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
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
  private val previewer = FakeExportPreviewer()
  private val thumbnailer = FakeVideoThumbnailer()
  private var free: Long? = null

  @BeforeTest
  fun setUp() = Dispatchers.setMain(dispatcher)

  @AfterTest
  fun tearDown() = Dispatchers.resetMain()

  private fun test(body: suspend TestScope.() -> Unit) = runTest(dispatcher) { body() }

  private suspend fun TestScope.model(tape: TapeId? = null): ExportModel {
    val id = tape ?: repository.add(Video, 3.minutes).id
    return ExportModel(
      repository,
      prober,
      FakeSettingsRepository(),
      exporter,
      FreeSpace {
        free
      },
      session,
      previewer,
      thumbnailer,
    ).also {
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
      val model =
        ExportModel(
          repository,
          prober,
          FakeSettingsRepository(),
          exporter,
          FreeSpace { free },
          session,
          previewer,
          thumbnailer,
        )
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

  @Test
  fun rename_onTheOptions_opensTheLabelMaker() =
    test {
      val model = model()
      val events = eventsOf(model)

      model.rename()
      runCurrent()

      assertEquals(
        listOf<Event>(
          Event.Rename(
            model.state.value.tape!!
              .id,
          ),
        ),
        events,
      )
    }

  @Test
  fun rename_whileTheCopyRuns_doesNothing() =
    test {
      val model = model()
      val events = eventsOf(model)
      model.start()
      runCurrent()

      model.rename()
      runCurrent()

      assertEquals(emptyList(), events)
    }

  @Test
  fun tapeRenamedElsewhere_showsTheNewName() =
    test {
      val model = model()
      val tape = model.state.value.tape!!

      repository.rename(tape.id, "Lake weekend")
      runCurrent()

      assertEquals(
        "Lake weekend",
        model.state.value.tape
          ?.name,
      )
    }

  @Test
  fun preview_whenOpened_isRenderedForEveryTextChoiceAtTheLabelMoment() =
    test {
      previewer.draws = true

      val model = model()

      assertEquals(
        listOf(OnScreenText.Off, OnScreenText.PlayAndCounter),
        previewer.requests.map { it.text }.take(2),
      )
      assertEquals(TextChoice.entries.size, previewer.requests.size)
      assertTrue(previewer.requests.all { it.at == 3.minutes / 10 })
      assertNotNull(model.options().preview)
      model.setText(TextChoice.DateStamp)
      assertNotNull(model.options().preview)
    }

  @Test
  fun preview_thatCannotBeRendered_showsTheVideosThumbnail() =
    test {
      val thumbnail = BlankImageBitmap()
      thumbnailer.outcome = ThumbnailOutcome.Made(Thumbnail(thumbnail) {})

      val model = model()

      assertEquals(thumbnail, model.options().preview)
      assertEquals(1, thumbnailer.requests.size)
      assertEquals(3.minutes / 10, thumbnailer.requests.single().at)
    }

  @Test
  fun preview_withNoFrameAndNoThumbnail_staysEmpty() =
    test {
      assertNull(model().options().preview)
    }

  @Test
  fun openedWhileItsCopyRuns_listsTheChoicesTheCopyWasStartedWith() =
    test {
      val first = model()
      val tape = first.state.value.tape!!
      first.setQuality(ExportQuality.P480)
      first.setText(TextChoice.PlayAndCounter)
      first.start()
      runCurrent()

      val progress = assertIs<Step.Progress>(model(tape.id).state.value.step)

      assertEquals(ExportQuality.P480, progress.choices.quality)
      assertEquals(TextChoice.PlayAndCounter, progress.choices.text)
    }
}
