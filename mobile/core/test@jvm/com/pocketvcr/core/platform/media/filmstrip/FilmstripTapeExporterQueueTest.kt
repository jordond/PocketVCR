package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.export.PartSource
import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.PartToPlay
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.wholeVideo
import com.pocketvcr.core.platform.media.ExportProgress
import com.pocketvcr.core.platform.media.ExportQuality
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.core.platform.media.OnScreenText
import com.pocketvcr.core.platform.media.ProbeOutcome
import dev.jordond.filmstrip.media.MediaSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

private val Held = VideoRef.File("held.mp4")
private val Free = VideoRef.File("free.mp4")

/**
 * What the exporter does when filmstrip is busy with a copy for the deck. The copy is held by a
 * resolver that does not answer, which it does while it holds the exporter's engine.
 */
class FilmstripTapeExporterQueueTest {
  private val entered = CompletableDeferred<Unit>()
  private val gate = CompletableDeferred<Unit>()
  private val compositions = CompositionFactory()
  private val resolver =
    VideoSourceResolver { video ->
      if (video == Held) {
        entered.complete(Unit)
        gate.await()
      }
      null as MediaSource?
    }
  private val prober =
    FakeVideoProber(ProbeOutcome.Playable(VideoInfo(4.seconds, IntSize(160, 90), frameRate = 30f)))
  private val filmstrip = RenderedMedia.filmstrip
  private val layouts = ExportLayouts(compositions, resolver, prober, filmstrip, Watermarks({ null }, prober))
  private val exporter = FilmstripTapeExporter(filmstrip, compositions, resolver, layouts)

  private val parts = listOf(PartToPlay.original(wholeVideo(PartId("p"), Free, 4.seconds)))

  private fun export() =
    exporter.export(
      parts,
      PictureRatio(16, 9),
      PartSource.Originals,
      VhsLook(),
      ExportQuality.P480,
      OnScreenText.Off,
      false,
      VideoRef.File("out.mp4"),
    )

  private fun test(body: suspend kotlinx.coroutines.CoroutineScope.() -> Unit) =
    runBlocking { withTimeout(10.seconds) { body() } }

  @Test
  fun export_whileACopyRuns_saysItIsWaitingAndABusyOneFailsBusy() =
    test {
      val copy = launch { exporter.copy(Held, 480, VideoRef.File("copy.mp4")).toList() }
      entered.await()
      val seen = Channel<ExportProgress>(Channel.UNLIMITED)
      val waiting = launch { export().collect { seen.send(it) } }

      assertEquals(ExportProgress.Waiting, seen.receive())
      assertEquals(listOf<ExportProgress>(ExportProgress.Failed(MediaError.Busy)), export().toList())

      waiting.cancel()
      copy.cancel()
    }

  @Test
  fun export_cancelledWhileWaiting_freesTheEngineForTheNextExport() =
    test {
      val copy = launch { exporter.copy(Held, 480, VideoRef.File("copy.mp4")).toList() }
      entered.await()
      val seen = Channel<ExportProgress>(Channel.UNLIMITED)
      val waiting = launch { export().collect { seen.send(it) } }
      assertEquals(ExportProgress.Waiting, seen.receive())

      waiting.cancel()
      waiting.join()
      gate.complete(Unit)
      copy.join()

      val last = export().toList().last()
      assertEquals(ExportProgress.Failed(MediaError.Unreadable), last)
    }
}
