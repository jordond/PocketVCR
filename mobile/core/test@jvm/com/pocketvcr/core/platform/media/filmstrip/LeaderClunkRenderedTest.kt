package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.export.ExportFrom
import com.pocketvcr.core.model.export.ExportQuality
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.export.TapeLeader
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.TapeFormat
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.play.PartToPlay
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.ExportProgress
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.testing.playable
import dev.jordond.filmstrip.media.MediaSource
import dev.jordond.filmstrip.media.ProbeResult
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private const val SampleRate = 48_000

// play_engage is 0.35 s long.
private val Clunk = 0.milliseconds..350.milliseconds

// Under the rest of the leader only the tape's hiss plays.
private val Hiss = 900.milliseconds..1_700.milliseconds

// The clunk peaks at -9 dBFS, so its loudest part is many times the hiss.
private const val ClunkOverHiss = 4.0

// A copy's length is on the frame grid, so it may end a frame either side of the sum.
private val LengthTolerance = 50.milliseconds

/**
 * Exports a copy with its leader on the JVM (ffmpeg) backend and listens to it: the clunk opens a deck's formats and
 * leaves the copy's length as it was.
 */
class LeaderClunkRenderedTest {
  private val factory = CompositionFactory()
  private val look = VhsLook(wear = 0f, tvGlass = false, seed = 7)
  private val video by lazy { RenderedMedia.numbered("clunk-video", id = 0) }
  private val prober = FakeVideoProber(playable(4.seconds, IntSize(ClipWidth, ClipHeight)))
  private val resolver =
    VideoSourceResolver { ref ->
      (ref as? VideoRef.File)?.takeIf { it.path == "video" }?.let { video }
    }
  private val layouts =
    ExportLayouts(
      factory,
      resolver,
      prober,
      RenderedMedia.filmstrip,
      WatermarkOverlays({ null }, prober),
      LeaderFiles(ResourceLeaderBars(), ResourceLeaderClunk()),
    )
  private val exporter = FilmstripTapeExporter(RenderedMedia.filmstrip, factory, resolver, layouts)

  private val part =
    PartToPlay.original(
      TapePart(
        PartId("video"),
        VideoRef.File("video"),
        sourceLength = 4.seconds,
        from = null,
        to = null,
        recordedAt = null,
        ready = true,
        displaySize = IntSize(ClipWidth, ClipHeight),
      ),
    )

  private fun exported(format: TapeFormat): File {
    val output = File.createTempFile("pocketvcr-clunk", ".mp4").also { it.deleteOnExit() }
    val progress =
      runBlocking {
        exporter
          .export(
            listOf(part),
            PictureRatio(16, 9),
            ExportFrom.Copies,
            look.copy(format = format),
            ExportQuality.P480,
            OnScreenText.Off,
            watermark = false,
            leader = true,
            VideoRef.File(output.absolutePath),
          ).toList()
      }
    assertIs<ExportProgress.Finished>(progress.last(), "the export finished: ${progress.last()}")
    return output
  }

  private fun samples(file: File): ShortArray {
    val process =
      ProcessBuilder(
        "ffmpeg",
        "-v",
        "error",
        "-i",
        file.absolutePath,
        "-ac",
        "1",
        "-ar",
        "$SampleRate",
        "-f",
        "s16le",
        "-",
      ).start()
    val bytes = process.inputStream.readBytes()
    check(process.waitFor() == 0) { "ffmpeg could not decode $file" }
    val shorts = ShortArray(bytes.size / 2)
    ByteBuffer
      .wrap(bytes)
      .order(ByteOrder.LITTLE_ENDIAN)
      .asShortBuffer()
      .get(shorts)
    return shorts
  }

  private fun ShortArray.rms(span: ClosedRange<Duration>): Double {
    val from = (span.start.inWholeMilliseconds * SampleRate / 1000).toInt()
    val to = (span.endInclusive.inWholeMilliseconds * SampleRate / 1000).toInt().coerceAtMost(size)
    val sum = (from until to).sumOf { this[it].toDouble() * this[it] }
    return sqrt(sum / (to - from))
  }

  private fun lengthOf(file: File): Duration =
    runBlocking {
      (RenderedMedia.filmstrip.probe(MediaSource.ofPath(file.absolutePath)) as ProbeResult.Success).info.duration
    }

  @Test
  fun export_ofADecksFormat_opensOnTheClunkAndKeepsItsLength() {
    if (!RenderedMedia.ready()) return
    for (format in listOf(TapeFormat.Vhs, TapeFormat.Betamax)) {
      val file = exported(format)
      val audio = samples(file)
      val clunk = audio.rms(Clunk)
      val hiss = audio.rms(Hiss)
      assertTrue(clunk > hiss * ClunkOverHiss, "$format: the clunk (rms $clunk) is louder than the hiss (rms $hiss)")
      val want = 4.seconds + TapeLeader.Length
      val length = lengthOf(file)
      assertTrue(abs((length - want).inWholeMilliseconds) <= LengthTolerance.inWholeMilliseconds, "$format: $length")
    }
  }

  @Test
  fun export_ofACamerasFormat_opensOnHissAlone() {
    if (!RenderedMedia.ready()) return
    for (format in listOf(TapeFormat.Hi8, TapeFormat.Cctv, TapeFormat.Broadcast)) {
      val audio = samples(exported(format))
      val start = audio.rms(Clunk)
      val hiss = audio.rms(Hiss)
      assertTrue(start < hiss * ClunkOverHiss, "$format: the start (rms $start) is no louder than the hiss (rms $hiss)")
    }
  }
}
