package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.export.ExportFrom
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.export.TapeLeader
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.PictureShape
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
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

// The leader is graded and worn as the tape is, so its blue may move this far on any channel.
private const val BlueTolerance = 48

// Under this, a column of the frame is a bar.
private const val BarLuma = 24.0

// PLAY is drawn in white, far brighter than the blue.
private const val PlayLuma = 180.0

// The columns either side of where the picture meets a bar, which filtering blends.
private const val Seam = 2

// PLAY sits in the top left, this far across and down as a share of the frame's height. The rest of the frame, to
// its very edges, is the leader's blue.
private const val PlayWidth = 0.4
private const val PlayHeight = 0.2

/**
 * Renders a copy's first frame, which is the leader's: blue as far as the first video's picture reaches, which is every
 * edge once the copy is cut to a shape.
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
    ExportLayouts(factory, resolver, prober, RenderedMedia.filmstrip, WatermarkOverlays({ null }, prober))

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
  ): RenderedFrame {
    val laid =
      runBlocking {
        layouts.compose(
          parts,
          frame,
          from,
          look.copy(shape = shape),
          OnScreenText.Off,
          watermark = false,
          leader = true,
        )
      } as LayoutOutcome.Composed
    return RenderedMedia.render(laid.composition, slot = 0)
  }

  private fun RenderedFrame.isBlack(x: Int) = (0 until height).all { y -> luma(x, y) < BarLuma }

  // PLAY is sized by the frame's height, so a narrow frame gives it more of its width.
  private fun RenderedFrame.underPlay(
    x: Int,
    y: Int,
  ) = x < height * PlayWidth && y < height * PlayHeight

  private fun RenderedFrame.showsPlay(): Boolean =
    (0 until height).any { y -> (0 until width).any { x -> underPlay(x, y) && luma(x, y) > PlayLuma } }

  private fun RenderedFrame.isBlue(
    x: Int,
    y: Int,
  ): Boolean {
    val at = (y * width + x) * 4
    val want = listOf(TapeLeader.Color shr 16 and 0xFF, TapeLeader.Color shr 8 and 0xFF, TapeLeader.Color and 0xFF)
    return want.indices.all { abs(channel(at + it) - want[it]) <= BlueTolerance }
  }

  private fun RenderedFrame.assertBlueToTheEdges(label: String) {
    val outside =
      (0 until height).flatMap { y -> (0 until width).map { x -> x to y } }.filterNot { (x, y) -> underPlay(x, y) }
    val notBlue = outside.count { (x, y) -> !isBlue(x, y) }
    assertTrue(notBlue == 0, "$label: $notBlue of ${outside.size} pixels are not the leader's blue (${width}x$height)")
  }

  @Test
  fun aTape_inEveryShape_startsBlueToTheEdges() {
    if (!RenderedMedia.ready()) return
    for (shape in PictureShape.entries) {
      val first = firstFrame(listOf(widePart, tallPart), PictureRatio(16, 9), ExportFrom.Copies, shape)
      first.assertBlueToTheEdges("tape in $shape")
      assertTrue(first.showsPlay(), "tape in $shape says PLAY")
    }
  }

  @Test
  fun aTape_whoseFirstVideoIsNotItsShape_startsBlueToTheEdgesOnceCut() {
    if (!RenderedMedia.ready()) return
    for (shape in PictureShape.entries - PictureShape.Original) {
      firstFrame(listOf(tallPart, widePart), PictureRatio(16, 9), ExportFrom.Copies, shape)
        .assertBlueToTheEdges("tall first in a wide tape, $shape")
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
    for (x in 0 until leader.width) {
      when {
        x < picture.first - Seam || x > picture.last + Seam -> {
          assertTrue(leader.isBlack(x), "column $x is a bar, as it is under the video")
        }
        x in picture.first + Seam..picture.last - Seam -> {
          val blue = (0 until leader.height).filterNot { y -> leader.underPlay(x - left, y) }
          assertTrue(blue.all { y -> leader.isBlue(x, y) }, "column $x is the video's and is blue")
        }
      }
    }
  }

  @Test
  fun oneWholeVideo_inEveryShape_startsBlueToTheEdges() {
    if (!RenderedMedia.ready()) return
    for (shape in PictureShape.entries) {
      firstFrame(listOf(widePart), PictureRatio(16, 9), ExportFrom.Originals, shape)
        .assertBlueToTheEdges("one video in $shape")
    }
  }
}
