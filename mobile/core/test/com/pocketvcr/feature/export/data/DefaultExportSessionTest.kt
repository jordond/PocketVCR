package com.pocketvcr.feature.export.data

import com.pocketvcr.core.domain.analytics.FakeAnalytics
import com.pocketvcr.core.domain.background.StoppedBy
import com.pocketvcr.core.domain.crash.FailureTrigger
import com.pocketvcr.core.domain.crash.MediaFailure
import com.pocketvcr.core.domain.export.ExportQuality
import com.pocketvcr.core.domain.export.ExportRequest
import com.pocketvcr.core.domain.export.ExportSourcesOutcome
import com.pocketvcr.core.domain.export.ExportState
import com.pocketvcr.core.domain.export.FakeExportActivity
import com.pocketvcr.core.domain.export.FakeExportSources
import com.pocketvcr.core.domain.export.OnScreenText
import com.pocketvcr.core.domain.export.PartSource
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.media.MediaError
import com.pocketvcr.core.domain.tape.DefaultTapeFrame
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PartToPlay
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.wholeVideo
import com.pocketvcr.core.platform.app.FakeAppForeground
import com.pocketvcr.core.platform.background.FakeExportBackground
import com.pocketvcr.core.platform.crash.FakeCrashReporter
import com.pocketvcr.core.platform.files.FakeExportFiles
import com.pocketvcr.core.platform.media.ExportProgress
import com.pocketvcr.core.platform.media.FakeTapeExporter
import com.pocketvcr.core.platform.media.TapeExporter
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.TimeSource

private val Tape = TapeId("tape-1")
private val TapeDate = Instant.parse("2024-07-06T10:00:00Z")
private val Request =
  ExportRequest(
    tape = Tape,
    name = "holiday",
    date = TapeDate,
    parts = listOf(wholeVideo(PartId("part"), VideoRef.File("holiday.mov"), 3.minutes)),
    frame = DefaultTapeFrame,
    source = PartSource.Originals,
    look = VhsLook(),
    quality = ExportQuality.P720,
    text = OnScreenText.Off,
    watermark = false,
  )
private val Output: VideoRef = VideoRef.File("holiday.mp4")

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultExportSessionTest {
  private val exporter = FakeTapeExporter()
  private val sources = FakeExportSources()
  private val activity = FakeExportActivity()
  private val files = FakeExportFiles()
  private val background = FakeExportBackground()
  private val crashReporter = FakeCrashReporter()
  private val analytics = FakeAnalytics()
  private val foreground = FakeAppForeground()

  private fun TestScope.session() =
    DefaultExportSession(
      exporter,
      sources,
      activity,
      backgroundScope,
      files,
      background,
      crashReporter,
      analytics,
      foreground,
      TimeSource.Monotonic,
    ).also {
      runCurrent()
    }

  private fun test(body: suspend TestScope.() -> Unit) = runTest(StandardTestDispatcher()) { body() }

  @Test
  fun session_whenCreated_sweepsTheOutputsOnce() =
    test {
      session()

      assertEquals(1, files.sweeps)
    }

  @Test
  fun start_whileRunning_isIgnored() =
    test {
      exporter.live = MutableSharedFlow()
      val session = session()
      session.start(Request)
      runCurrent()

      session.start(Request.copy(name = "other"))
      runCurrent()

      assertEquals(1, exporter.requests.size)
      assertEquals(listOf(Output), files.created)
    }

  @Test
  fun cancel_running_deletesThePartialFileAndReturnsToIdle() =
    test {
      exporter.live = MutableSharedFlow()
      val session = session()
      session.start(Request)
      runCurrent()

      session.cancel()
      runCurrent()

      assertEquals(ExportState.Idle, session.state.value)
      assertEquals(listOf(Output), files.deleted)
    }

  @Test
  fun export_thatFinishes_datesTheCopyWithTheTapesDateBeforeItIsHandedOn() =
    test {
      exporter.script = listOf(ExportProgress.Started, ExportProgress.Finished(Output))
      val session = session()
      var datedWhenFinished: List<Pair<VideoRef, Instant>>? = null
      backgroundScope.launch {
        session.state.first { it is ExportState.Finished }
        datedWhenFinished = files.dated.toList()
      }

      session.start(Request)
      runCurrent()

      assertEquals(listOf(Output to TapeDate), datedWhenFinished)
    }

  @Test
  fun export_thatFails_datesNothing() =
    test {
      exporter.script = listOf(ExportProgress.Started, ExportProgress.Failed(MediaError.NoSpace))
      val session = session()

      session.start(Request)
      runCurrent()

      assertEquals(emptyList(), files.dated)
    }

  @Test
  fun finished_saysHowLargeTheCopyCameOut() =
    test {
      files.bytes = 2_900_000L
      exporter.script = listOf(ExportProgress.Started, ExportProgress.Finished(Output))
      val session = session()
      session.start(Request)
      runCurrent()

      assertEquals(ExportState.Finished(Tape, Output, "holiday", bytes = 2_900_000L), session.state.value)
    }

  @Test
  fun discard_finished_deletesTheOutput() =
    test {
      exporter.script = listOf(ExportProgress.Started, ExportProgress.Finished(Output))
      val session = session()
      session.start(Request)
      runCurrent()
      assertEquals(ExportState.Finished(Tape, Output, "holiday"), session.state.value)

      session.discard()
      runCurrent()

      assertEquals(ExportState.Idle, session.state.value)
      assertEquals(listOf(Output), files.deleted)
    }

  @Test
  fun export_thatFails_endsFailed() =
    test {
      exporter.script =
        listOf(ExportProgress.Running(0.4f, 10.seconds), ExportProgress.Failed(MediaError.NoSpace))
      val session = session()

      session.start(Request)
      runCurrent()

      assertEquals(ExportState.Failed(Tape, MediaError.NoSpace), session.state.value)
    }

  @Test
  fun start_afterAFinishedExport_deletesTheEarlierFile() =
    test {
      exporter.script = listOf(ExportProgress.Finished(Output))
      val session = session()
      session.start(Request)
      runCurrent()

      session.start(Request.copy(name = "second"))
      runCurrent()

      assertEquals(listOf(Output), files.deleted)
      assertEquals(listOf(Output, VideoRef.File("second.mp4")), files.created)
    }

  @Test
  fun export_whenTheOutputCannotBeMade_endsFailed() =
    test {
      files.failure = IllegalStateException("no folder")
      val session = session()

      session.start(Request)
      runCurrent()

      assertEquals(ExportState.Failed(Tape, MediaError.Unknown("no folder")), session.state.value)
    }

  @Test
  fun export_whenTheExporterThrows_endsFailed() =
    test {
      val session =
        DefaultExportSession(
          ThrowingExporter,
          sources,
          activity,
          backgroundScope,
          files,
          background,
          crashReporter,
          analytics,
          foreground,
          TimeSource.Monotonic,
        ).also { runCurrent() }

      session.start(Request)
      runCurrent()

      assertEquals(ExportState.Failed(Tape, MediaError.Unknown("encoder")), session.state.value)
      assertEquals(listOf(MediaFailure(MediaError.Unknown("encoder"), FailureTrigger.Export)), crashReporter.failures)
    }

  @Test
  fun export_thatEndsWithoutAResult_endsFailed() =
    test {
      exporter.script = listOf(ExportProgress.Running(0.5f, null))
      val session = session()

      session.start(Request)
      runCurrent()

      assertIs<ExportState.Failed>(session.state.value)
    }

  @Test
  fun cancel_beforeTheExportHasStarted_stillDeletesTheEarlierFile() =
    test {
      exporter.script = listOf(ExportProgress.Finished(Output))
      val session = session()
      session.start(Request)
      runCurrent()

      session.start(Request.copy(name = "second"))
      session.cancel()
      runCurrent()

      assertEquals(ExportState.Idle, session.state.value)
      assertEquals(listOf(Output), files.deleted)
    }

  @Test
  fun export_thatFinishes_tellsTheBackgroundItBeganRanAndEnded() =
    test {
      exporter.script =
        listOf(ExportProgress.Started, ExportProgress.Running(0.4f, null), ExportProgress.Finished(Output))
      val session = session()

      session.start(Request)
      runCurrent()

      assertEquals(listOf("begin holiday", "progress 0.4", "end"), background.events)
    }

  @Test
  fun export_thatFails_tellsTheBackgroundItEnded() =
    test {
      exporter.script = listOf(ExportProgress.Failed(MediaError.NoSpace))
      val session = session()

      session.start(Request)
      runCurrent()

      assertEquals(listOf("begin holiday", "end"), background.events)
    }

  @Test
  fun export_whenTheExporterThrows_tellsTheBackgroundItEnded() =
    test {
      val session =
        DefaultExportSession(
          ThrowingExporter,
          sources,
          activity,
          backgroundScope,
          files,
          background,
          crashReporter,
          analytics,
          foreground,
          TimeSource.Monotonic,
        ).also { runCurrent() }

      session.start(Request)
      runCurrent()

      assertEquals(listOf("begin holiday", "end"), background.events)
    }

  @Test
  fun cancel_running_tellsTheBackgroundItEnded() =
    test {
      exporter.live = MutableSharedFlow()
      val session = session()
      session.start(Request)
      runCurrent()

      session.cancel()
      runCurrent()

      assertEquals(listOf("begin holiday", "end"), background.events)
    }

  @Test
  fun export_ofSeveralVideos_isHandedTheFilesTheSourcesChose() =
    test {
      val chosen =
        Request.parts.map {
          PartToPlay.copy(
            it,
            VideoRef.File("copy.mp4"),
            size = null,
            length = it.sourceLength,
          )
        }
      sources.outcome = ExportSourcesOutcome.Ready(chosen)
      exporter.script = listOf(ExportProgress.Finished(Output))
      val session = session()

      session.start(Request.copy(source = PartSource.Copies))
      runCurrent()

      assertEquals(chosen, exporter.requests.single().parts)
      assertEquals(Request.frame, exporter.requests.single().frame)
      assertEquals(PartSource.Copies, sources.madeFor.single().source)
      assertEquals(Request.parts, sources.madeFor.single().parts)
    }

  @Test
  fun export_whenACopyCannotBeHad_failsWithItsReasonAndWritesNoFile() =
    test {
      sources.outcome = ExportSourcesOutcome.Failed(MediaError.NoSpace)
      val session = session()

      session.start(Request)
      runCurrent()

      assertEquals(ExportState.Failed(Tape, MediaError.NoSpace), session.state.value)
      assertEquals(emptyList(), exporter.requests)
      assertEquals(emptyList(), files.created)
    }

  @Test
  fun export_whileCopiesAreMade_waitsAndThenRuns() =
    test {
      sources.making = true
      val gate = CompletableDeferred<Unit>().also { sources.gate = it }
      exporter.live = MutableSharedFlow()
      val session = session()

      session.start(Request)
      runCurrent()
      assertEquals(ExportState.Running(Tape, 0.5f, null, waiting = true), session.state.value)
      assertFalse(activity.writing.value)
      assertEquals(emptyList(), exporter.requests)

      gate.complete(Unit)
      runCurrent()
      assertEquals(ExportState.Running(Tape, 0f, null), session.state.value)
      assertTrue(activity.writing.value)
      assertEquals(1, exporter.requests.size)
    }

  @Test
  fun export_behindAnotherCopy_saysItIsWaitingUntilItBegins() =
    test {
      val live = MutableSharedFlow<ExportProgress>()
      exporter.live = live
      val session = session()
      session.start(Request)
      runCurrent()

      live.emit(ExportProgress.Waiting)
      runCurrent()
      assertEquals(ExportState.Running(Tape, 0f, null, waiting = true), session.state.value)

      live.emit(ExportProgress.Started)
      runCurrent()
      assertEquals(ExportState.Running(Tape, 0f, null), session.state.value)
    }

  @Test
  fun cancel_fromThePlatform_cancelsTheExport() =
    test {
      exporter.live = MutableSharedFlow()
      val session = session()
      session.start(Request)
      runCurrent()

      background.cancel?.invoke(StoppedBy.User)
      runCurrent()

      assertEquals(ExportState.Idle, session.state.value)
      assertEquals(listOf(Output), files.deleted)
      assertEquals(listOf("begin holiday", "end"), background.events)
    }
}

private object ThrowingExporter : TapeExporter {
  override fun export(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: PartSource,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
    watermark: Boolean,
    output: VideoRef,
  ): Flow<ExportProgress> = flow { throw IllegalStateException("encoder") }

  override fun copy(
    video: VideoRef,
    heightPx: Int,
    output: VideoRef,
  ): Flow<ExportProgress> = flow { throw IllegalStateException("encoder") }

  override suspend fun estimate(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: PartSource,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
  ): Long? = null

  override suspend fun frameHeight(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: PartSource,
    look: VhsLook,
  ): Int? = null
}
