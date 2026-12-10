package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.export.ExportFrom
import com.pocketvcr.core.model.export.ExportQuality
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.look.TapeFormat
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.FrameGrid
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.play.PartToPlay
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.ExportProgress
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.motion.ReducedMotion
import com.pocketvcr.testing.playable
import dev.jordond.filmstrip.codec.AudioCodec
import dev.jordond.filmstrip.codec.VideoCodec
import dev.jordond.filmstrip.edit.compositionOf
import dev.jordond.filmstrip.effects.filters.camcorder.Camcorder
import dev.jordond.filmstrip.effects.overlay.ImageOverlay
import dev.jordond.filmstrip.export.ExportSpec
import dev.jordond.filmstrip.export.ExportStatus
import dev.jordond.filmstrip.export.HdrMode
import dev.jordond.filmstrip.geometry.Corner
import dev.jordond.filmstrip.media.ImageSource
import dev.jordond.filmstrip.media.MediaSink
import dev.jordond.filmstrip.media.MediaSource
import dev.jordond.filmstrip.media.ProbeResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * Each video is numbered by its frames, so a frame says which video and which frame of it it is.
 */
class ExportRenderedTest {
  private val factory = CompositionFactory()
  private val look = VhsLook(wear = 0f, tvGlass = false, seed = 7)
  private val frame = PictureRatio(16, 9)
  private val a by lazy { RenderedMedia.numbered("export-a", id = 0) }
  private val b by lazy { RenderedMedia.numbered("export-b", id = 1) }
  private val prober =
    FakeVideoProber(playable(4.seconds, IntSize(ClipWidth, ClipHeight)))
  private val resolver =
    VideoSourceResolver { video -> (video as? VideoRef.File)?.let { files[it.path] } }
  private val watermarkPng =
    ByteArrayOutputStream()
      .also { out ->
        ImageIO.write(
          BufferedImage(WatermarkWidth, WatermarkHeight, BufferedImage.TYPE_INT_ARGB).also { image ->
            for (x in 0 until WatermarkWidth) for (y in 0 until WatermarkHeight) image.setRGB(x, y, WhitePixel)
          },
          "png",
          out,
        )
      }.toByteArray()
  private val layouts =
    ExportLayouts(
      factory,
      resolver,
      prober,
      RenderedMedia.filmstrip,
      WatermarkOverlays({ watermarkPng }, prober),
      LeaderFiles({ null }, { null }),
    )
  private val exporter = FilmstripTapeExporter(RenderedMedia.filmstrip, factory, resolver, layouts)

  private val extra = mutableMapOf<String, MediaSource>()
  private val files: Map<String, MediaSource>
    get() = mapOf("a" to a, "b" to b) + extra

  private fun part(
    name: String,
    fromFrame: Long,
    frames: Long,
  ) = PartToPlay.original(
    TapePart(
      PartId(name),
      VideoRef.File(name),
      sourceLength = 4.seconds,
      from = FrameGrid.frames(fromFrame).takeIf { fromFrame > 0 },
      to = FrameGrid.frames(fromFrame + frames),
      recordedAt = null,
      ready = true,
    ),
  )

  private fun exported(
    parts: List<PartToPlay>,
    look: VhsLook = this.look,
    text: OnScreenText = OnScreenText.Off,
    from: ExportFrom = ExportFrom.Copies,
    watermark: Boolean = false,
    leader: Boolean = false,
  ): MediaSource {
    val output = File.createTempFile("pocketvcr-export", ".mp4").also { it.deleteOnExit() }
    val progress =
      runBlocking {
        exporter
          .export(
            parts,
            frame,
            from,
            look,
            ExportQuality.P480,
            text,
            watermark,
            leader,
            VideoRef.File(output.absolutePath),
          ).toList()
      }
    assertIs<ExportProgress.Finished>(progress.last(), "the export finished: ${progress.last()}")
    return MediaSource.ofPath(output.absolutePath)
  }

  private fun render(
    source: MediaSource,
    slot: Int,
  ) = RenderedMedia.render(compositionOf { clip(source) }, slot)

  private fun lengthOf(source: MediaSource): Duration =
    runBlocking {
      (RenderedMedia.filmstrip.probe(source) as ProbeResult.Success).info.duration
    }

  private fun decodeAll(source: MediaSource): List<RenderedFrame> {
    val path = (source as MediaSource.Path).path
    val process =
      ProcessBuilder(
        "ffmpeg",
        "-v",
        "error",
        "-i",
        path,
        "-vf",
        "scale=$ClipWidth:$ClipHeight:flags=area,format=gray",
        "-f",
        "rawvideo",
        "-",
      ).start()
    val bytes = process.inputStream.readBytes()
    check(process.waitFor() == 0) { "ffmpeg could not decode $path" }
    val size = ClipWidth * ClipHeight
    return (0 until bytes.size / size).map { index ->
      val rgba = ByteArray(size * 4)
      for (pixel in 0 until size) {
        val grey = bytes[index * size + pixel]
        for (channel in 0 until 3) rgba[pixel * 4 + channel] = grey
        rgba[pixel * 4 + 3] = -1
      }
      RenderedFrame(ClipWidth, ClipHeight, rgba)
    }
  }

  @Test
  fun export_ofTwoVideos_hasEveryFrameOnceInOrderFromItsInPoint() {
    if (!RenderedMedia.ready()) return
    // Neither in point is a multiple of three, which would hide a seek that rounds to the millisecond.
    val copy = exported(listOf(part("a", 4, 56), part("b", 16, 64)))

    val numbers = decodeAll(copy).map { it.readNumber() }

    println("export, frames read in order: $numbers")
    assertEquals(TapeFrames, numbers.size, "the copy has one frame for each frame of the parts")
    assertTrue(abs((lengthOf(copy) - 4.seconds).inWholeMilliseconds) <= 100, "length ${lengthOf(copy)}")
    for ((slot, read) in numbers.withIndex()) {
      val expected = if (slot < FirstFrames) 0 to 4 + slot else 1 to 16 + slot - FirstFrames
      assertEquals(expected, read, "frame $slot of the copy")
    }
  }

  @Test
  fun export_ofTwoVideos_hasTheJoinInTheSecondVideosFirstSecondAndNotAfterIt() {
    if (!RenderedMedia.ready()) return
    val second = part("b", 15, 60)
    val together = exported(listOf(part("a", 0, 60), second))
    val alone = exported(listOf(second))

    val inJoin = render(together, 60 + 12).meanAbsDiff(render(alone, 12))
    val afterJoin = render(together, 60 + 40).meanAbsDiff(render(alone, 40))
    val ofFirst = render(together, 20).readNumber()
    println("export: the join differs from the video alone by $inJoin, the rest of it by $afterJoin")

    assertEquals(0 to 20, ofFirst)
    assertTrue(inJoin > afterJoin * JoinShowsBy + Noise, "the join is in the copy: $inJoin against $afterJoin")
    assertTrue(afterJoin < Noise * 2, "after its first second the video is as it is alone: $afterJoin")
  }

  @Test
  fun export_ofAPartThatCannotBeRead_failsBeforeWritingAnything() {
    val output = File.createTempFile("pocketvcr-export", ".mp4").also { it.delete() }
    val gone = PartToPlay.original(part("missing", 0, 60).part)

    val progress =
      runBlocking {
        exporter
          .export(
            listOf(gone),
            frame,
            ExportFrom.Copies,
            look,
            ExportQuality.P480,
            OnScreenText.Off,
            false,
            false,
            VideoRef.File(output.path),
          ).toList()
      }

    assertEquals(listOf<ExportProgress>(ExportProgress.Failed(MediaError.Unreadable)), progress)
    assertTrue(!output.exists(), "nothing was written")
  }

  private object Reduced : ReducedMotion {
    override val enabled: StateFlow<Boolean> = MutableStateFlow(true)
  }

  @Test
  fun exportLayout_whenMotionIsReduced_isStillTheWholeJoin() {
    if (!RenderedMedia.ready()) return
    val parts = listOf(part("a", 0, 60), part("b", 15, 60))
    runBlocking {
      val whole =
        (
          layouts.compose(
            parts,
            frame,
            ExportFrom.Copies,
            look,
            OnScreenText.Off,
            watermark = false,
            leader = false,
          ) as LayoutOutcome.Composed
        ).composition
      val player = TapeLayout(factory, resolver, prober, { null }, Reduced).also { it.load(parts, frame) }
      val reduced = checkNotNull(player.compose(look))
      val slot = 60 + 12

      val exportFrame = RenderedMedia.render(whole, slot)
      val playerFrame = RenderedMedia.render(reduced, slot)
      val rolling =
        RenderedMedia.render(
          factory.create(
            parts.map {
              ResolvedPart(
                it.part,
                files.getValue((it.part.video as VideoRef.File).path),
                PlayedSize(IntSize(ClipWidth, ClipHeight)),
              )
            },
            frame,
            look,
            rollJoin = true,
          ),
          slot,
        )

      assertTrue(exportFrame.meanAbsDiff(rolling) < Noise, "the export's join is the rolling one")
      assertTrue(exportFrame.meanAbsDiff(playerFrame) > Noise, "the player's reduced join has no band")
    }
  }

  // The overlay as made before several videos.
  private fun overlayBefore(
    look: VhsLook,
    size: IntSize,
  ) = ImageOverlay(
    image = ImageSource.ofBytes(watermarkPng),
    corner = Corner.BottomEnd,
    margin = InsetOfShortSide,
    scale = watermarkScale(look.shape.crop?.aspect ?: (size.width.toFloat() / size.height)),
  )

  // A video as written before there were several: one source, laid by `create(source)`.
  private fun writtenBefore(
    source: MediaSource,
    look: VhsLook,
    text: OnScreenText,
    overlay: ImageOverlay?,
  ): MediaSource {
    val output = File.createTempFile("pocketvcr-before", ".mp4").also { it.deleteOnExit() }
    val spec =
      ExportSpec(
        heightPx = ExportQuality.P480.heightPx,
        videoCodec = VideoCodec.H264,
        audioCodec = AudioCodec.Aac,
        frameRate = null,
        hdr = HdrMode.ToneMapToSdr,
        keyFrameInterval = null,
      )
    val progress =
      runBlocking {
        RenderedMedia.filmstrip
          .export(
            factory.create(source, look, text, overlay),
            spec,
            MediaSink.ofPath(output.absolutePath),
          ).toList()
      }
    assertIs<ExportStatus.Success>(progress.last(), "written before: ${progress.last()}")
    return MediaSource.ofPath(output.absolutePath)
  }

  private fun wholeVideoExport(
    name: String,
    source: MediaSource,
    size: IntSize,
    look: VhsLook,
    text: OnScreenText,
    watermark: Boolean = false,
  ) {
    extra[name] = source
    prober.outcome = playable(4.seconds, size)
    val whole =
      PartToPlay.original(
        TapePart(PartId(name), VideoRef.File(name), 4.seconds, from = null, to = null, recordedAt = null, ready = true),
      )
    val overlay = overlayBefore(look, size).takeIf { watermark }
    val label = "$name ${look.format} ${look.shape} $text watermark=$watermark"

    // The compositions are compared as rendered, which is exact; an encode adds noise of its own.
    val laid =
      runBlocking {
        layouts.compose(
          listOf(whole),
          frame,
          ExportFrom.Originals,
          look,
          text,
          watermark,
          leader = false,
        )
      } as LayoutOutcome.Composed
    val before = factory.create(source, look, text, overlay)
    for (slot in listOf(0, 15, 60, 119)) {
      val seenNow = RenderedMedia.render(laid.composition, slot)
      val seenBefore = RenderedMedia.render(before, slot)
      assertEquals(seenBefore.width to seenBefore.height, seenNow.width to seenNow.height, "size of $label")
      assertTrue(seenNow.meanAbsDiff(seenBefore) < Identical, "frame $slot of $label is as it was before")
    }

    val now = exported(listOf(whole), look, text, ExportFrom.Originals, watermark)
    val written = writtenBefore(source, look, text, overlay)
    assertEquals(lengthOf(written), lengthOf(now), "length of $label")
    assertEquals(
      render(written, 0).let {
        it.width to it.height
      },
      render(now, 0).let { it.width to it.height },
      "size of $label",
    )
    // The height the qualities are offered up to is the one written, give or take the encoder's even rounding.
    val offered = runBlocking { layouts.frameHeight(listOf(whole), frame, ExportFrom.Originals, look) }
    val expected = minOf(checkNotNull(offered), ExportQuality.P480.heightPx)
    assertTrue(abs(render(now, 0).height - expected) <= 2, "$label is ${render(now, 0).height} tall, offered $expected")
  }

  @Test
  fun exportLayout_ofOneWholeVideoWithItsOwnDate_stampsThatDateAndNotTheTapes() {
    if (!RenderedMedia.ready()) return
    val recorded = Instant.parse("2021-06-06T12:00:00Z")
    val tapes = Instant.parse("2019-03-03T09:00:00Z")
    extra["dated"] = a
    val whole =
      PartToPlay.original(
        TapePart(
          PartId("dated"),
          VideoRef.File("dated"),
          4.seconds,
          from = null,
          to = null,
          recordedAt = recorded,
          ready = true,
        ),
      )

    val laid =
      runBlocking {
        layouts.compose(
          listOf(whole),
          frame,
          ExportFrom.Originals,
          look,
          OnScreenText.DateStamp(tapes),
          watermark = false,
          leader = false,
        )
      } as LayoutOutcome.Composed

    val stamp =
      laid.composition.clips
        .single()
        .effects
        .filterIsInstance<Camcorder>()
        .single()
    assertEquals(look.dateStamp(recorded).recordedAt, stamp.recordedAt)
  }

  @Test
  fun export_ofOneWholeVideo_isTheCompositionItHadBeforeSeveral_forEveryShapeSizeAndFormat() {
    if (!RenderedMedia.ready()) return
    val stamp = OnScreenText.DateStamp(Instant.parse("2020-05-05T10:00:00Z"))
    val sources =
      mapOf(
        "landscape" to (a to IntSize(ClipWidth, ClipHeight)),
        "portrait" to
          (
            RenderedMedia.numbered("whole-portrait", id = 2, width = ClipHeight, height = ClipWidth) to
              IntSize(ClipHeight, ClipWidth)
          ),
        "over1080" to (RenderedMedia.numbered("whole-4k", id = 3, width = 2160, height = 1224) to IntSize(2160, 1224)),
      )
    for ((index, entry) in sources.entries.withIndex()) {
      val (name, held) = entry
      val (source, size) = held
      for (format in RenderedMedia.sampled(listOf(TapeFormat.Vhs, TapeFormat.Cctv), keep = 1, offset = index)) {
        wholeVideoExport(name, source, size, look.copy(format = format), stamp)
      }
    }
    wholeVideoExport("landscape", a, IntSize(ClipWidth, ClipHeight), look, OnScreenText.Off)
  }

  @Test
  fun export_ofOneWholeVideoForAGuest_hasTheWatermarkItHadBeforeSeveral() {
    if (!RenderedMedia.ready()) return
    val portrait = RenderedMedia.numbered("whole-portrait", id = 2, width = ClipHeight, height = ClipWidth)
    wholeVideoExport("landscape", a, IntSize(ClipWidth, ClipHeight), look, OnScreenText.Off, watermark = true)
    wholeVideoExport("portrait", portrait, IntSize(ClipHeight, ClipWidth), look, OnScreenText.Off, watermark = true)
    val cropped = look.copy(shape = PictureShape.entries.first { it.crop != null })
    wholeVideoExport("landscape", a, IntSize(ClipWidth, ClipHeight), cropped, OnScreenText.Off, watermark = true)
    wholeVideoExport("portrait", portrait, IntSize(ClipHeight, ClipWidth), cropped, OnScreenText.Off, watermark = true)
  }

  private companion object {
    const val JoinShowsBy = 2.0
    const val Noise = 2.0

    // An extra pass or a missing overlay differs far more.
    const val Identical = 0.1
    const val FirstFrames = 56
    const val TapeFrames = 120
    const val WatermarkWidth = 40
    const val WatermarkHeight = 12
    const val WhitePixel = -1
  }
}
