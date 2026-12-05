package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.export.OwnText
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.FrameGrid
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.video.VideoRef
import dev.jordond.filmstrip.edit.Composition
import dev.jordond.filmstrip.media.MediaSource
import kotlinx.datetime.LocalDateTime
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/**
 * Renders a title as long as the picture holds and checks it stays inside the title-safe margin, so the capacity
 * matches the font. The date is off, so the title is all that differs from a copy with no text.
 */
class OwnTextRenderedTest {
  private val factory = CompositionFactory()
  private val look = VhsLook(wear = 0f, tvGlass = false, seed = 7)

  private val wide by lazy { RenderedMedia.numbered("own-wide", id = 0) }
  private val tall by lazy { RenderedMedia.numbered("own-tall", id = 1, width = ClipHeight, height = ClipWidth) }

  private fun playing(
    name: String,
    source: MediaSource,
    size: IntSize,
  ) = ResolvedPart(
    TapePart(PartId(name), VideoRef.File(name), 4.seconds, null, FrameGrid.frames(60), null, ready = true),
    source,
    PlayedSize(size),
  )

  private fun own(title: String) =
    OnScreenText.Own(OwnText(title = title, at = LocalDateTime(1994, 6, 14, 15, 32), showsDate = false))

  @Test
  fun title_atCapacity_staysInsideTheSafeMarginInEveryShape() {
    if (!RenderedMedia.ready()) return
    val failures = mutableListOf<String>()
    for (shape in PictureShape.entries.filter { it.crop != null }) {
      val shaped = look.copy(shape = shape)
      val parts = listOf(playing("a", wide, IntSize(ClipWidth, ClipHeight)))

      fun compose(text: OnScreenText) = factory.create(parts, PictureRatio(16, 9), shaped, text)
      val box = titleBox(::compose)
      println("title in $shape: $box")
      // The picture fills the frame when it is cut.
      if (!box.fitsSafeWidth(box.width)) failures += "$shape: $box"
    }
    assertTrue(failures.isEmpty(), failures.joinToString("\n"))
  }

  @Test
  fun title_onAPortraitVideoOnAWideOriginalTape_isFittedToThePortraitPicture() {
    if (!RenderedMedia.ready()) return
    val parts = listOf(playing("b", tall, IntSize(ClipHeight, ClipWidth)))

    fun compose(text: OnScreenText) = factory.create(parts, PictureRatio(16, 9), look, text)

    val box = titleBox(::compose)

    println("title on a portrait video: $box")
    // The copy may sit the portrait picture in bars, so its width comes from its height.
    assertTrue(box.fitsSafeWidth(box.height * ClipHeight / ClipWidth), "$box")
  }

  // Wide letters so a title at capacity reaches the end of its line.
  private fun titleBox(compose: (OnScreenText) -> Composition): Box =
    boxOf(
      RenderedMedia.render(compose(own("M".repeat(LongTitle))), 10),
      RenderedMedia.render(compose(OnScreenText.Off), 10),
    )

  private class Box(
    val count: Int,
    val left: Int,
    val right: Int,
    val width: Int,
    val height: Int,
  ) {
    // Checks the title is no wider than the title-safe width of a picture [picture] pixels wide.
    fun fitsSafeWidth(picture: Int): Boolean =
      count >= MinPixels && right - left + 1 <= picture * (1 - 2 * SafeX) + Slack

    override fun toString() = "$count pixels in x $left..$right of ${width}x$height"
  }

  private fun boxOf(
    with: RenderedFrame,
    without: RenderedFrame,
  ): Box {
    var count = 0
    var left = with.width
    var right = -1
    // The title is the top half's only change.
    for (y in 0 until with.height / 2) {
      for (x in 0 until with.width) {
        if (abs(with.luma(x, y) - without.luma(x, y)) > TitlePixel) {
          count++
          left = minOf(left, x)
          right = maxOf(right, x)
        }
      }
    }
    return Box(count, left, right, with.width, with.height)
  }

  private companion object {
    const val LongTitle = 60
    const val TitlePixel = 30
    const val MinPixels = 40
    const val SafeX = 0.08
    const val Slack = 3
  }
}
