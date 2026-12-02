package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.FrameGrid
import com.pocketvcr.core.model.tape.NoZoom
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.PictureTurn
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.video.VideoRef
import dev.jordond.filmstrip.edit.compositionOf
import dev.jordond.filmstrip.effects.geometry.Crop
import dev.jordond.filmstrip.effects.geometry.Scale
import dev.jordond.filmstrip.geometry.AspectRatio
import dev.jordond.filmstrip.geometry.Fit
import dev.jordond.filmstrip.media.MediaSource
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * The look has no wear, so only the stamp and the frame act.
 */
class StampAndFrameRenderedTest {
  private val factory = CompositionFactory()
  private val look = VhsLook(wear = 0f, tvGlass = false, seed = 7)
  private val recorded = Instant.parse("1998-07-04T15:30:00Z")
  private val stamp = OnScreenText.DateStamp(recorded)

  private val a by lazy { RenderedMedia.numbered("stamp-a", id = 0) }
  private val b by lazy { RenderedMedia.numbered("stamp-b", id = 1) }

  private fun playing(
    name: String,
    source: MediaSource,
    frames: Long,
    from: Long = 0,
    recordedAt: Instant? = null,
    size: IntSize? = null,
    turn: PictureTurn = PictureTurn.None,
    zoom: Float = NoZoom,
  ) = ResolvedPart(
    TapePart(
      PartId(name),
      VideoRef.File(name),
      sourceLength = 4.seconds,
      from = FrameGrid.frames(from).takeIf { from > 0 },
      to = FrameGrid.frames(from + frames),
      recordedAt = recordedAt,
      ready = true,
      turn = turn,
      zoom = zoom,
    ),
    source,
    size?.let(::PlayedSize),
  )

  @Test
  fun dateStamp_everyCroppingShape_isWholeOnThePicture_onEveryPath() {
    if (!RenderedMedia.ready()) return
    val original = stampBox(Path.Single, PictureShape.Original)
    assertTrue(original.whole, "the uncropped stamp is the baseline: $original")
    for (shape in PictureShape.entries.filter { it.crop != null }) {
      for (path in Path.entries) {
        val box = stampBox(path, shape)
        println("stamp on $path in $shape: $box")
        assertTrue(box.whole, "the stamp is cut by the $shape crop on $path: $box")
      }
    }
  }

  @Test
  fun dateStamp_aLaterPartsClock_readsTheRealTimeOfItsFrames() {
    if (!RenderedMedia.ready()) return
    val wide = PictureRatio(16, 9)
    val recordedB = Instant.parse("2020-05-05T10:00:00Z")
    // B begins 3 s in, at its own 15th frame; 45 frames later it has run 1.5 s, so its clock reads 1.5 s on.
    val tape =
      factory.create(
        listOf(playing("a", a, 90), playing("b", b, 90, from = 15, recordedAt = recordedB)),
        wide,
        look,
        stamp,
      )
    val alone =
      factory.create(listOf(playing("b", b, 90, from = 15, recordedAt = recordedB)), wide, look, stamp)
    val later =
      factory.create(listOf(playing("b", b, 90, from = 15, recordedAt = recordedB + 1.seconds)), wide, look, stamp)

    val inTape = RenderedMedia.render(tape, 90 + 45)
    val reference = RenderedMedia.render(alone, 45)
    val oneSecondOn = RenderedMedia.render(later, 45)

    assertTrue(inTape.meanAbsDiff(reference) < IdenticalWithin, "the clock agrees with the clock of the part alone")
    assertTrue(oneSecondOn.meanAbsDiff(reference) > IdenticalWithin, "the check can see a second")
  }

  @Test
  fun frame_everyOrderOfFourParts_isTheSizeTheFrameIsGivenInEveryShape() {
    if (!RenderedMedia.ready()) return
    val small = IntSize(160, 90)
    val sizes = listOf(IntSize(342, 192), IntSize(90, 160), IntSize(178, 100), IntSize(180, 102))
    val parts =
      sizes.mapIndexed { index, size ->
        playing(
          "p$index",
          RenderedMedia.numbered("perm-$index", id = index, width = size.width, height = size.height),
          30,
          size = size,
        )
      }
    val frame = PictureRatio(16, 9)

    val failures = mutableListOf<String>()
    for (shape in PictureShape.entries) {
      val ratio = shape.crop ?: frame
      val given = checkNotNull(frameSizeOf(ratio, sizes, cropped = shape.crop != null))
      // Uncut clips are fitted by filmstrip's frame rule, whose width follows the first clip's canvas in
      // whole pixels: off by about 0.5 x H / h + 0.5 for the frame's height H and the first clip's height h.
      // This bound waits on filmstrip's Contain canvas fix.
      val smallest = sizes.minOf { it.height }
      val bound = if (shape.crop == null) ceil(0.5 * given.height / smallest + 0.5).toInt() else 0
      for (order in RenderedMedia.sampled(permutations(parts), keep = 5, offset = shape.ordinal)) {
        val names =
          order.joinToString("") {
            it.part.id.value
              .removePrefix("p")
          }
        try {
          val seen = RenderedMedia.render(factory.create(order, frame, look.copy(shape = shape)), 10)
          assertEquals(given.height, seen.height, "$shape $names")
          assertTrue(
            abs(given.width - seen.width) <= bound,
            "$shape $names: the width is ${seen.width}, not ${given.width}",
          )
        } catch (failed: Throwable) {
          failures += "$shape $names: ${failed.message.orEmpty().lines().first().take(FailureLine)}"
        }
      }
    }
    assertTrue(failures.isEmpty(), failures.joinToString("\n"))
  }

  @Test
  fun frame_aZoomedAndATurnedPartAmongOthers_joinsInTheSizeTheFrameIsGivenInEveryShape() {
    if (!RenderedMedia.ready()) return
    val wide = IntSize(160, 90)
    val odd = IntSize(178, 100)
    val source = { name: String, id: Int, size: IntSize ->
      RenderedMedia.numbered(name, id = id, width = size.width, height = size.height)
    }
    val parts =
      listOf(
        playing("plain", source("zoom-plain", 0, wide), 15, size = wide),
        playing("zoomed", source("zoom-zoomed", 1, wide), 15, size = wide, zoom = 2f),
        playing("turned", source("zoom-turned", 2, odd), 15, size = odd, turn = PictureTurn(1, mirrored = true)),
        playing("both", source("zoom-both", 3, odd), 15, size = odd, turn = PictureTurn(3), zoom = 1.5f),
      )
    val frame = PictureRatio(16, 9)

    val failures = mutableListOf<String>()
    for (shape in PictureShape.entries) {
      val given = checkNotNull(frameSizeOf(shape.crop ?: frame, parts.mapNotNull { it.shown }, shape.crop != null))
      try {
        val seen = RenderedMedia.render(factory.create(parts, frame, look.copy(shape = shape)), 40)
        assertEquals(given.height, seen.height, "$shape")
      } catch (failed: Throwable) {
        failures += "$shape: ${failed.message.orEmpty().lines().first().take(FailureLine)}"
      }
    }
    assertTrue(failures.isEmpty(), failures.joinToString("\n"))
  }

  /**
   * filmstrip 0.6.1 joins every clip at the planned size, so a tape-scope crop renders and could replace ShapeCut.
   */
  @Test
  fun tapeScopeCrop_withTheFramesOwnContainAndScale_renders() {
    if (!RenderedMedia.ready()) return
    val wide = RenderedMedia.numbered("scope-wide", id = 0, width = 160, height = 90)
    val tall = RenderedMedia.numbered("scope-tall", id = 1, width = 90, height = 160)
    val ratio = PictureRatio(4, 3)
    val height = checkNotNull(frameSizeOf(ratio, listOf(IntSize(160, 90), IntSize(90, 160)), cropped = true)).height
    val composition =
      compositionOf {
        clip(wide)
        clip(tall)
        effects {
          add(Crop(AspectRatio(4, 3)))
          add(Crop(AspectRatio(4, 3), Fit.Contain))
          add(Scale(height))
        }
      }

    val failure = runCatching { RenderedMedia.render(composition, 20) }.exceptionOrNull()

    assertNull(failure, "the crop was refused: $failure")
  }

  private fun <T> permutations(items: List<T>): List<List<T>> =
    if (items.size <= 1) {
      listOf(items)
    } else {
      items.flatMapIndexed { index, item ->
        permutations(items.filterIndexed { i, _ -> i != index }).map {
          listOf(item) +
            it
        }
      }
    }

  @Test
  fun frame_everyMixOfShapesAndSizesUnderEveryLook_rendersInOneSizeWithTheStampWhole() = mixes(known = true)

  /**
   * A video not on the device yet, or whose probe failed, has no size, and the tape must still play.
   */
  @Test
  fun frame_everyMixWithNoSizeKnown_stillRendersInOneSize() = mixes(known = false)

  private fun mixes(known: Boolean) {
    if (!RenderedMedia.ready()) return
    val wide =
      playing(
        "w",
        RenderedMedia.numbered(
          "mix-wide",
          id = 0,
          width = 160,
          height = 90,
        ),
        60,
        size =
          IntSize(160, 90).takeIf {
            known
          },
      )
    val tall =
      playing(
        "t",
        RenderedMedia.numbered(
          "mix-tall",
          id = 1,
          width = 90,
          height = 160,
        ),
        60,
        size =
          IntSize(90, 160).takeIf {
            known
          },
      )
    val square =
      playing(
        "s",
        RenderedMedia.numbered("mix-square", id = 2, width = 120, height = 120),
        60,
        size = IntSize(120, 120).takeIf { known },
      )
    // Cut to 4:3, 180x320 is 180x135 and cut to 9:16, 180x102 is 57x102: sizes ffmpeg rounds down to even.
    val oddTall =
      playing(
        "o",
        RenderedMedia.numbered("mix-odd-tall", id = 3, width = 180, height = 320),
        60,
        size = IntSize(180, 320).takeIf { known },
      )
    val oddWide =
      playing(
        "d",
        RenderedMedia.numbered("mix-odd-wide", id = 4, width = 180, height = 102),
        60,
        size = IntSize(180, 102).takeIf { known },
      )
    val tapes =
      listOf(
        listOf(wide, tall),
        listOf(tall, wide, square),
        listOf(oddTall, wide),
        listOf(oddWide, oddTall, square),
      )
    val frame = PictureRatio(16, 9)

    val failures = mutableListOf<String>()
    for (shape in PictureShape.entries) {
      for (order in RenderedMedia.sampled(tapes, keep = 1, offset = shape.ordinal + if (known) 0 else 2)) {
        val names = order.joinToString("") { it.part.id.value }
        try {
          val last = 60 * (order.size - 1) + 45
          val shaped = look.copy(shape = shape)
          val bare = factory.create(order, frame, shaped)
          val sizes = mutableSetOf<Pair<Int, Int>>()
          RenderedMedia.render(bare, 20).let { sizes += it.width to it.height }
          val without = RenderedMedia.render(bare, last)
          val with = RenderedMedia.render(factory.create(order, frame, shaped, stamp), last)
          sizes += without.width to without.height
          sizes += with.width to with.height
          val box = stampBoxOf(with, without)
          // With no size known no clip is cut and the pictures sit in the shape's frame, so the stamp is not checked.
          assertTrue(!known || box.whole, "$shape $names slot $last: the stamp is not whole: $box")
          assertEquals(1, sizes.size, "$shape $names lands in one size: $sizes")
        } catch (failed: Throwable) {
          failures += "$shape $names: ${failed.message.orEmpty().lines().first().take(FailureLine)}"
        }
      }
    }
    assertTrue(failures.isEmpty(), failures.joinToString("\n"))
  }

  private enum class Path { Single, Parts, PartsInAFrame }

  private class Box(
    val count: Int,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val width: Int,
    val height: Int,
  ) {
    // A cut stamp touches an edge.
    val whole: Boolean
      get() = count >= MinPixels && left > 0 && top > 0 && right < width - 1 && bottom < height - 1

    override fun toString() = "$count pixels in x $left..$right, y $top..$bottom of ${width}x$height"
  }

  // The pixels where a frame with the stamp differs from the same frame without it.
  private fun stampBox(
    path: Path,
    shape: PictureShape,
  ): Box {
    val shaped = look.copy(shape = shape)
    val parts = listOf(playing("a", a, 60, size = IntSize(ClipWidth, ClipHeight)))

    fun compose(text: OnScreenText) =
      when (path) {
        Path.Single -> factory.create(a, shaped, text)
        Path.Parts -> factory.create(parts, null, shaped, text)
        Path.PartsInAFrame -> factory.create(parts, PictureRatio(16, 9), shaped, text)
      }
    return stampBoxOf(RenderedMedia.render(compose(stamp), 10), RenderedMedia.render(compose(OnScreenText.Off), 10))
  }

  private fun stampBoxOf(
    with: RenderedFrame,
    without: RenderedFrame,
  ): Box {
    var count = 0
    var left = with.width
    var top = with.height
    var right = -1
    var bottom = -1
    for (y in 0 until with.height) {
      for (x in 0 until with.width) {
        if (abs(with.luma(x, y) - without.luma(x, y)) > StampPixel) {
          count++
          left = minOf(left, x)
          right = maxOf(right, x)
          top = minOf(top, y)
          bottom = maxOf(bottom, y)
        }
      }
    }
    return Box(count, left, top, right, bottom, with.width, with.height)
  }

  private companion object {
    const val FailureLine = 160
    const val StampPixel = 30
    const val MinPixels = 40
    const val IdenticalWithin = 0.05
  }
}
