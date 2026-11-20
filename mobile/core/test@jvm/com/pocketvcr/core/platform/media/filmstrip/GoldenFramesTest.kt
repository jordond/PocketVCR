package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.export.OnScreenText
import com.pocketvcr.core.domain.look.PictureShape
import com.pocketvcr.core.domain.look.TapeFormat
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.VideoRef
import dev.jordond.filmstrip.media.MediaSource
import java.awt.image.BufferedImage
import java.io.File
import java.util.TimeZone
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * A tape of one whole video, rendered, in every format, and in every shape for two of them. The
 * frames in `testResources@jvm/goldens` were rendered from `media/golden.mp4`, which is kept so
 * that only the decoder and the filters can move them. The plain ones were written before the
 * composition was laid out for several parts. The stamped ones were written when the stamp moved
 * to the video's own clip, and again when it was put after the shape. The square ones were
 * written again for filmstrip 0.5.0, whose exact crop centres the square cut a pixel over.
 * The widescreen ones were written when that shape was added.
 */
class GoldenFramesTest {
  private val slots = listOf(0, 15, 66)
  private val shapedFormats = listOf(TapeFormat.Vhs, TapeFormat.Cctv)

  @Test
  fun tapeOfOne_everyFormat_plainFramesMatchTheGoldens() {
    if (!RenderedMedia.ready()) return
    val source = RenderedMedia.kept("golden.mp4")
    for (format in TapeFormat.entries) {
      for (slot in slots) {
        check(
          "${format.name.lowercase()}-plain-$slot",
          render(source, format, PictureShape.Original, OnScreenText.Off, slot),
        )
      }
    }
  }

  @Test
  fun tapeOfOne_everyFormat_stampedFramesMatchTheGoldens() {
    if (!RenderedMedia.ready()) return
    val source = RenderedMedia.kept("golden.mp4")
    for (format in TapeFormat.entries) {
      for (slot in slots) {
        check("${format.name.lowercase()}-stamp-$slot", render(source, format, PictureShape.Original, stamp, slot))
      }
    }
  }

  @Test
  fun tapeOfOne_everyShape_stampedFramesMatchTheGoldens() {
    if (!RenderedMedia.ready()) return
    val source = RenderedMedia.kept("golden.mp4")
    for (format in shapedFormats) {
      for (shape in PictureShape.entries.filter { it.crop != null }) {
        val name = "${format.name.lowercase()}-stamp-$ShapedSlot-${shape.name.lowercase()}"
        check(name, render(source, format, shape, stamp, ShapedSlot))
      }
    }
  }

  @Test
  fun tapeOfOneThroughTheParts_isTheSameFrame() {
    if (!RenderedMedia.ready()) return
    val source = RenderedMedia.kept("golden.mp4")
    val whole =
      TapePart(
        PartId("golden"),
        VideoRef.File("golden"),
        3.seconds,
        from = null,
        to = null,
        recordedAt = null,
        ready = true,
      )
    for (shape in PictureShape.entries) {
      val look = VhsLook(format = TapeFormat.Cctv, shape = shape, seed = Seed)
      val single = withUtc { RenderedMedia.render(CompositionFactory().create(source, look, stamp), ShapedSlot) }
      val parts =
        withUtc {
          RenderedMedia.render(
            CompositionFactory().create(
              listOf(PlayingPart(whole, source, PlayedSize(IntSize(ClipWidth, ClipHeight)))),
              null,
              look,
              stamp,
            ),
            ShapedSlot,
          )
        }
      assertTrue(single.shareDiffering(parts, Levels) <= Tolerance, "${shape.name}: the parts path draws another frame")
    }
  }

  @Test
  fun theMetric_seesASecondOfTheStampsClockAndAOnePixelCropShiftByAClearMargin() {
    if (!RenderedMedia.ready()) return
    val source = RenderedMedia.kept("golden.mp4")
    val look = VhsLook(format = TapeFormat.Cctv, seed = Seed)
    // From 15:29:59 to 15:30:00 three digits turn over, which is what a second does once a minute.
    val before = OnScreenText.DateStamp(stamp.undated - 1.seconds)
    val now = withUtc { RenderedMedia.render(CompositionFactory().create(source, look, before), ShapedSlot) }
    val later =
      withUtc {
        val next = stamp
        RenderedMedia.render(CompositionFactory().create(source, look, next), ShapedSlot)
      }

    val clock = now.shareDiffering(later, Levels)
    val crop = now.shareDiffering(now.shifted(1), Levels)

    println("a second of the clock moves ${clock * 100} percent of pixels, a one pixel shift ${crop * 100} percent")
    assertTrue(clock > Tolerance * SensitivityMargin, "the metric would not see the clock move: $clock")
    assertTrue(crop > Tolerance * SensitivityMargin, "the metric would not see a one pixel shift: $crop")
  }

  private fun <T> withUtc(block: () -> T): T {
    val zone = TimeZone.getDefault()
    TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    try {
      return block()
    } finally {
      TimeZone.setDefault(zone)
    }
  }

  private fun render(
    source: MediaSource,
    format: TapeFormat,
    shape: PictureShape,
    text: OnScreenText,
    slot: Int,
  ): Rendered =
    withUtc {
      val look = VhsLook(format = format, shape = shape, seed = Seed)
      RenderedMedia.render(CompositionFactory().create(source, look, text), slot)
    }

  private fun check(
    name: String,
    actual: Rendered,
  ) {
    val written = System.getenv(WriteGoldens)
    if (written != null && "-stamp-" in name) {
      File(written, "$name.png").also { it.parentFile.mkdirs() }.let { ImageIO.write(actual.toImage(), "png", it) }
      return
    }
    val stream = checkNotNull(javaClass.getResourceAsStream("/goldens/$name.png")) { "no golden $name" }
    val golden = stream.use { ImageIO.read(it) }.toRendered()
    val share = actual.shareDiffering(golden, Levels)
    println("golden $name: ${share * 100} percent of pixels differ by more than $Levels levels")
    assertTrue(share <= Tolerance, "$name has ${share * 100} percent of its pixels off its golden")
  }

  private companion object {
    const val Seed = 5
    const val ShapedSlot = 15
    const val SensitivityMargin = 3

    /** A pixel is off its golden when a channel is more than this many levels of 255 away. */
    const val Levels = 4

    /**
     * The share of pixels that may be off their golden: 0.05 percent, which is 0.0005 as a share.
     * The goldens are made by ffmpeg 9.0.2 and CI installs that build, so a golden does not move
     * with the machine. What is left is the decoder's and the filters' arithmetic, which a
     * different SIMD path moves by a level or two, not by more than [Levels]. The sensitivity
     * test holds the margin: a second of the stamp's clock moves 3.6 times this share, and a one
     * pixel shift far more.
     */
    const val Tolerance = 0.0005
    const val WriteGoldens = "POCKETVCR_WRITE_GOLDENS"
    val stamp = OnScreenText.DateStamp(Instant.parse("1998-07-04T15:30:00Z"))
  }
}

private fun Rendered.toImage(): BufferedImage =
  BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB).also { image ->
    for (y in 0 until height) {
      for (x in 0 until width) {
        val at = (y * width + x) * 4
        val argb =
          (0xFF shl 24) or ((rgba[at].toInt() and 0xFF) shl 16) or
            ((rgba[at + 1].toInt() and 0xFF) shl 8) or (rgba[at + 2].toInt() and 0xFF)
        image.setRGB(x, y, argb)
      }
    }
  }

private fun BufferedImage.toRendered(): Rendered {
  val bytes = ByteArray(width * height * 4)
  for (y in 0 until height) {
    for (x in 0 until width) {
      val argb = getRGB(x, y)
      val at = (y * width + x) * 4
      bytes[at] = (argb shr 16).toByte()
      bytes[at + 1] = (argb shr 8).toByte()
      bytes[at + 2] = argb.toByte()
      bytes[at + 3] = 0xFF.toByte()
    }
  }
  return Rendered(width, height, bytes)
}
