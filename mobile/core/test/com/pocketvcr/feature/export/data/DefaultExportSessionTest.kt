package com.pocketvcr.feature.export.data

import com.pocketvcr.core.domain.export.ExportRequest
import com.pocketvcr.core.domain.export.ExportState
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.platform.background.FakeExportBackground
import com.pocketvcr.core.platform.files.FakeExportFiles
import com.pocketvcr.core.platform.media.ExportProgress
import com.pocketvcr.core.platform.media.ExportQuality
import com.pocketvcr.core.platform.media.FakeTapeExporter
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.core.platform.media.OnScreenText
import com.pocketvcr.core.platform.media.TapeExporter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.seconds

private val Tape = TapeId("tape-1")
private val Request =
  ExportRequest(
    tape = Tape,
    name = "holiday",
    video = VideoRef.File("holiday.mov"),
    look = VhsLook(),
    quality = ExportQuality.P720,
    text = OnScreenText.Off,
    watermark = false,
  )
private val Output: VideoRef = VideoRef.File("holiday.mp4")

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultExportSessionTest {
  private val exporter = FakeTapeExporter()
  private val files = FakeExportFiles()
  private val background = FakeExportBackground()

  private fun TestScope.session() =
    DefaultExportSession(exporter, backgroundScope, files, background).also { runCurrent() }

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
      val session = DefaultExportSession(ThrowingExporter, backgroundScope, files, background).also { runCurrent() }

      session.start(Request)
      runCurrent()

      assertEquals(ExportState.Failed(Tape, MediaError.Unknown("encoder")), session.state.value)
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
      val session = DefaultExportSession(ThrowingExporter, backgroundScope, files, background).also { runCurrent() }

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
  fun cancel_fromThePlatform_cancelsTheExport() =
    test {
      exporter.live = MutableSharedFlow()
      val session = session()
      session.start(Request)
      runCurrent()

      background.cancel?.invoke()
      runCurrent()

      assertEquals(ExportState.Idle, session.state.value)
      assertEquals(listOf(Output), files.deleted)
      assertEquals(listOf("begin holiday", "end"), background.events)
    }
}

private object ThrowingExporter : TapeExporter {
  override fun export(
    video: VideoRef,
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
    video: VideoRef,
    look: VhsLook,
    quality: ExportQuality,
    text: OnScreenText,
  ): Long? = null
}
