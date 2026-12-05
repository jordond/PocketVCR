package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.export.ExportFrom
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.export.TapeLeader
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.look.TapeFormat
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.play.PartToPlay
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.testing.playable
import dev.jordond.filmstrip.media.MediaSource
import kotlinx.coroutines.runBlocking
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

// The leader is graded and worn as the tape is, so its colour may move this far on any channel.
private const val ColorTolerance = 48

// Under this, a column of the frame is a bar.
private const val BarLuma = 24.0

// Each label is drawn in white. The CCTV vignette darkens its corner, so this is well under white.
private const val LabelLuma = 120.0

// The columns either side of where the picture meets a bar, which filtering blends.
private const val Seam = 2

// The columns either side of where one colour bar meets the next. The bars are scaled to the clip's frame and again
// to the copy's, so their edges blend wider than the picture's.
private const val BarSeam = 4

// The label sits in a top corner, this far across and down as a share of the frame's height. The rest of the frame,
// to its very edges, is the leader.
private const val LabelWidth = 0.4
private const val LabelHeight = 0.2

// Broadcast's grade, as LookEffects lays it: Saturation(1.35) on Rec. 709 luma, then Contrast(1.1) about mid grey,
// multiplied out before one clamp.
private const val BroadcastSaturation = 1.35
private const val BroadcastContrast = 1.1

// The snow starts this many frames in (1.6 s at 30 fps).
private const val SnowFrame = 48

// Snow is noise: across a strip of the frame its luma spreads at least this far, with no more than this much colour.
// The grade runs over the snow, and Hi8's warms grey snow to about 24; the blue and the bars it replaces are over 150.
private const val SnowLumaSpread = 20.0
private const val SnowChroma = 48.0

// The four strips along the edges each are this share of the frame.
private const val EdgeShare = 0.15

private val Bars =
  listOf(
    Triple(191, 191, 191),
    Triple(191, 191, 0),
    Triple(0, 191, 191),
    Triple(0, 191, 0),
    Triple(191, 0, 191),
    Triple(191, 0, 0),
    Triple(0, 0, 191),
  )

private fun rgbOf(color: Int) = Triple(color shr 16 and 0xFF, color shr 8 and 0xFF, color and 0xFF)

private fun broadcastGraded(bar: Triple<Int, Int, Int>): Triple<Int, Int, Int> {
  val (r, g, b) = bar.toList().map { it / 255.0 }
  val luma = 0.2126 * r + 0.7152 * g + 0.0722 * b
  val graded =
    listOf(r, g, b).map { v ->
      val saturated = luma + (v - luma) * BroadcastSaturation
      (((saturated - 0.5) * BroadcastContrast + 0.5).coerceIn(0.0, 1.0) * 255).roundToInt()
    }
  return Triple(graded[0], graded[1], graded[2])
}

/**
 * Renders a copy's first frame, which is the leader's: its colour, or Broadcast's bars, as far as the first video's
 * picture reaches, which is every edge once the copy is cut to a shape.
 */
class LeaderRenderedTest {
  private val factory = CompositionFactory()
  private val look = VhsLook(wear = 0f, tvGlass = false, seed = 7)
  private val wide by lazy { RenderedMedia.numbered("leader-wide", id = 0) }
  private val tall by lazy { RenderedMedia.numbered("leader-tall", id = 1, width = ClipHeight, height = ClipWidth) }
  private val prober = FakeVideoProber(playable(4.seconds, IntSize(ClipWidth, ClipHeight)))
  private val files: Map<String, MediaSource>
    get() = mapOf("wide" to wide, "tall" to tall)
  private val resolver = VideoSourceResolver { video -> (video as? VideoRef.File)?.let { files[it.path] } }
  private val layouts =
    ExportLayouts(
      factory,
      resolver,
      prober,
      RenderedMedia.filmstrip,
      WatermarkOverlays({ null }, prober),
      LeaderFiles(ResourceLeaderBars(), ResourceLeaderClunk()),
    )

  private fun part(
    name: String,
    size: IntSize,
  ) = PartToPlay.original(
    TapePart(
      PartId(name),
      VideoRef.File(name),
      sourceLength = 4.seconds,
      from = null,
      to = null,
      recordedAt = null,
      ready = true,
      displaySize = size,
    ),
  )

  private val widePart get() = part("wide", IntSize(ClipWidth, ClipHeight))
  private val tallPart get() = part("tall", IntSize(ClipHeight, ClipWidth))

  private fun firstFrame(
    parts: List<PartToPlay>,
    frame: PictureRatio,
    from: ExportFrom,
    shape: PictureShape,
    format: TapeFormat = TapeFormat.Vhs,
    slot: Int = 0,
  ): RenderedFrame {
    val laid =
      runBlocking {
        layouts.compose(
          parts,
          frame,
          from,
          look.copy(shape = shape, format = format),
          OnScreenText.Off,
          watermark = false,
          leader = true,
        )
      } as LayoutOutcome.Composed
    return RenderedMedia.render(laid.composition, slot)
  }

  private fun RenderedFrame.isBlack(x: Int) = (0 until height).all { y -> luma(x, y) < BarLuma }

  // The label is sized by the frame's height, so a narrow frame gives it more of its width. CH 03 is top right.
  private fun RenderedFrame.underLabel(
    x: Int,
    y: Int,
    format: TapeFormat,
  ): Boolean {
    val across = if (format == TapeFormat.Broadcast) width - 1 - x else x
    return across < height * LabelWidth && y < height * LabelHeight
  }

  private fun RenderedFrame.showsLabel(format: TapeFormat): Boolean =
    (0 until height).any { y -> (0 until width).any { x -> underLabel(x, y, format) && luma(x, y) > LabelLuma } }

  private fun RenderedFrame.isNear(
    x: Int,
    y: Int,
    want: Triple<Int, Int, Int>,
  ): Boolean {
    val at = (y * width + x) * 4
    return want.toList().withIndex().all { (i, c) -> abs(channel(at + i) - c) <= ColorTolerance }
  }

  /**
   * Gives the colour [format]'s leader has at column [x], or null on a seam between two bars.
   */
  private fun RenderedFrame.leaderAt(
    x: Int,
    format: TapeFormat,
  ): Triple<Int, Int, Int>? {
    if (format != TapeFormat.Broadcast) return rgbOf(TapeLeader.of(format).color)
    val bar = x * Bars.size / width
    val seams = (1 until Bars.size).map { it * width / Bars.size }
    if (seams.any { abs(it - x) <= BarSeam }) return null
    return broadcastGraded(Bars[bar])
  }

  private fun RenderedFrame.assertLeaderToTheEdges(
    format: TapeFormat,
    label: String,
  ) {
    val outside =
      (0 until height)
        .flatMap { y -> (0 until width).map { x -> x to y } }
        .filterNot { (x, y) -> underLabel(x, y, format) }
        .mapNotNull { (x, y) -> leaderAt(x, format)?.let { Triple(x, y, it) } }
    val off = outside.count { (x, y, want) -> !isNear(x, y, want) }
    assertTrue(off == 0, "$label: $off of ${outside.size} pixels are not the $format leader (${width}x$height)")
  }

  @Test
  fun aTape_inEveryFormatAndShape_startsWithTheLeaderToTheEdges() {
    if (!RenderedMedia.ready()) return
    for (format in TapeFormat.entries) {
      for (shape in PictureShape.entries) {
        val first = firstFrame(listOf(widePart, tallPart), PictureRatio(16, 9), ExportFrom.Copies, shape, format)
        first.assertLeaderToTheEdges(format, "$format tape in $shape")
        assertTrue(first.showsLabel(format), "$format tape in $shape shows its label")
      }
    }
  }

  @Test
  fun aTape_whoseFirstVideoIsNotItsShape_startsWithTheLeaderToTheEdgesOnceCut() {
    if (!RenderedMedia.ready()) return
    for (format in TapeFormat.entries) {
      for (shape in PictureShape.entries - PictureShape.Original) {
        firstFrame(listOf(tallPart, widePart), PictureRatio(16, 9), ExportFrom.Copies, shape, format)
          .assertLeaderToTheEdges(format, "$format, tall first in a wide tape, $shape")
      }
    }
  }

  /**
   * The output frame is measured from the first video, so a first video left in its own shape in a tape of another
   * has bars, and the blue has the same.
   */
  @Test
  fun aTape_whoseFirstVideoIsNotItsShape_leftInItsOwn_isBlueWhereThatVideoIs() {
    if (!RenderedMedia.ready()) return
    val leader = firstFrame(listOf(tallPart, widePart), PictureRatio(16, 9), ExportFrom.Copies, PictureShape.Original)

    // The tall video stands as tall as the wide frame, in the middle of it.
    val pictureWidth = leader.height * ClipHeight / ClipWidth
    val left = (leader.width - pictureWidth) / 2
    val picture = left until left + pictureWidth
    val blue = rgbOf(TapeLeader.Blue)
    for (x in 0 until leader.width) {
      when {
        x < picture.first - Seam || x > picture.last + Seam -> {
          assertTrue(leader.isBlack(x), "column $x is a bar, as it is under the video")
        }
        x in picture.first + Seam..picture.last - Seam -> {
          val inside = (0 until leader.height).filterNot { y -> leader.underLabel(x - left, y, TapeFormat.Vhs) }
          assertTrue(inside.all { y -> leader.isNear(x, y, blue) }, "column $x is the video's and is blue")
        }
      }
    }
  }

  @Test
  fun oneWholeVideo_inEveryFormatAndShape_startsWithTheLeaderToTheEdges() {
    if (!RenderedMedia.ready()) return
    for (format in TapeFormat.entries) {
      for (shape in PictureShape.entries) {
        firstFrame(listOf(widePart), PictureRatio(16, 9), ExportFrom.Originals, shape, format)
          .assertLeaderToTheEdges(format, "$format, one video in $shape")
      }
    }
  }

  private fun RenderedFrame.strips(): Map<String, List<Pair<Int, Int>>> {
    val across = (width * EdgeShare).toInt()
    val down = (height * EdgeShare).toInt()

    fun area(
      xs: IntRange,
      ys: IntRange,
    ) = ys.flatMap { y -> xs.map { x -> x to y } }
    return mapOf(
      "left" to area(0 until across, 0 until height),
      "right" to area(width - across until width, 0 until height),
      "top" to area(0 until width, 0 until down),
      "bottom" to area(0 until width, height - down until height),
    )
  }

  private fun RenderedFrame.chroma(
    x: Int,
    y: Int,
  ): Int {
    val at = (y * width + x) * 4
    val rgb = (0..2).map { channel(at + it) }
    return rgb.max() - rgb.min()
  }

  private fun RenderedFrame.assertSnowToTheEdges(label: String) {
    for ((edge, pixels) in strips()) {
      val lumas = pixels.map { (x, y) -> luma(x, y) }
      val mean = lumas.average()
      val spread = sqrt(lumas.sumOf { (it - mean) * (it - mean) } / lumas.size)
      val chroma = pixels.map { (x, y) -> chroma(x, y) }.average()
      assertTrue(spread > SnowLumaSpread, "$label: the $edge edge is noise (luma spread $spread)")
      assertTrue(chroma < SnowChroma, "$label: the $edge edge has no colour (chroma $chroma)")
    }
  }

  @Test
  fun aTape_inEveryFormat_endsItsLeaderOnSnowAfterItsPicture() {
    if (!RenderedMedia.ready()) return
    for (format in TapeFormat.entries) {
      val parts = listOf(widePart, tallPart)
      val frame = PictureRatio(16, 9)
      firstFrame(parts, frame, ExportFrom.Copies, PictureShape.Widescreen, format, SnowFrame - 1)
        .assertLeaderToTheEdges(format, "$format, the frame before the snow")
      firstFrame(parts, frame, ExportFrom.Copies, PictureShape.Widescreen, format, SnowFrame + 1)
        .assertSnowToTheEdges("$format, early in the snow")
    }
  }
}
