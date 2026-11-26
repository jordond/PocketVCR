package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.domain.look.PictureRatio
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.tape.FrameGrid
import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.VideoRef
import dev.jordond.filmstrip.edit.Composition
import dev.jordond.filmstrip.edit.compositionOf
import dev.jordond.filmstrip.effects.filters.tape.TapeSettle
import dev.jordond.filmstrip.effects.filters.vhs.TapeSpeed
import dev.jordond.filmstrip.effects.filters.vhs.Tracking
import dev.jordond.filmstrip.effects.filters.vhs.Vhs
import dev.jordond.filmstrip.effects.geometry.Crop
import dev.jordond.filmstrip.geometry.AspectRatio
import dev.jordond.filmstrip.geometry.Fit
import dev.jordond.filmstrip.media.MediaSource
import dev.jordond.filmstrip.motion.Easing
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The join and the layout around it, rendered by filmstrip's ffmpeg backend. The look has no wear,
 * so the tape effect leaves every picture alone and what is left is the join's own.
 */
class JoinRenderedTest {
  private val factory = CompositionFactory()
  private val look = VhsLook(wear = 0f, tvGlass = false, seed = 7)

  private val a by lazy { RenderedMedia.numbered("join-a", id = 0) }
  private val b by lazy { RenderedMedia.numbered("join-b", id = 1) }

  private fun part(
    id: String,
    source: MediaSource,
    from: Long,
    to: Long,
  ) = PlayingPart(
    TapePart(
      PartId(id),
      VideoRef.File(id),
      sourceLength = 4.seconds,
      from = FrameGrid.frames(from).takeIf { from > 0 },
      to = FrameGrid.frames(to),
      recordedAt = null,
      ready = true,
    ),
    source,
  )

  /** A, from its start for [firstFrames], then B from its frame [BFrom] for [BFrames]: B's join starts at that frame. */
  private fun tape(
    firstFrames: Long,
    rollJoin: Boolean = true,
  ): Composition =
    factory.create(
      listOf(part("a", a, 0, firstFrames), part("b", b, BFrom, BFrom + BFrames)),
      PictureRatio(16, 9),
      look,
      rollJoin = rollJoin,
    )

  private fun bandAt(
    firstFrames: Long,
    frameOfHead: Int,
  ): Double {
    val slot = (firstFrames + frameOfHead).toInt()
    val full = RenderedMedia.render(tape(firstFrames), slot)
    val still = RenderedMedia.render(tape(firstFrames, rollJoin = false), slot)
    return full.rowDiffs(still).bandCentre()
  }

  @Test
  fun join_atEveryStartOnTheGrid_beginsAtTheTopAndRollsDownOnce() {
    if (!RenderedMedia.ready()) return
    for (firstFrames in RenderedMedia.sampled(listOf(120L, 75L, 61L, 91L), keep = 2)) {
      // The band fades as the join settles, so it is looked for while it is still strong.
      val samples = listOf(0, 6, 12, 18, 24).map { bandAt(firstFrames, it) }
      println(
        "join starting at frame $firstFrames: band centre by frame of the join ${samples.map { "%.2f".format(it) }}",
      )
      assertTrue(min(samples.first(), 1 - samples.first()) < TopWithin, "starts at the top: $samples")
      assertTrue(samples[2] in LowerFrom..LowerTo, "is lower in the middle: $samples")
      assertTrue(
        samples.zipWithNext().all { (before, after) ->
          after > before
        },
        "rolls down and does not come round: $samples",
      )
      assertTrue(samples.last() > LastFrom, "has crossed most of the picture by the last frame looked at: $samples")
    }
  }

  @Test
  fun join_afterTheHead_isGone_andTheFrameIsTheSourceFrame() {
    if (!RenderedMedia.ready()) return
    val firstFrames = 75L
    val after = RenderedMedia.render(tape(firstFrames), (firstFrames + Join.HeadFrames).toInt())
    val source =
      RenderedMedia.render(
        factory.create(listOf(part("b", b, BFrom + Join.HeadFrames, BFrom + BFrames)), PictureRatio(16, 9), look),
        0,
      )

    assertEquals(1 to (BFrom + Join.HeadFrames).toInt(), after.readNumber())
    assertTrue(after.meanAbsDiff(source) < Exact, "the frame after the head is the source frame as it is")
  }

  @Test
  fun join_settles_soItsLastFrameIsNearlyTheSourceFrame() {
    if (!RenderedMedia.ready()) return
    val firstFrames = 75L
    val composition = tape(firstFrames, rollJoin = false)
    val plain = tapeOfB()

    val first = RenderedMedia.render(composition, firstFrames.toInt()).meanAbsDiff(RenderedMedia.render(plain, 0))
    val last =
      RenderedMedia
        .render(composition, (firstFrames + Join.HeadFrames - 1).toInt())
        .meanAbsDiff(RenderedMedia.render(plain, Join.HeadFrames - 1))
    println("the join's tint: ${"%.2f".format(first)} on its first frame, ${"%.2f".format(last)} on its last")

    assertTrue(last < first / SettledBy, "the join has settled by its last frame: $first then $last")
  }

  /** B alone from the join's first frame, with no join: the source frames as they are. */
  private fun tapeOfB(): Composition =
    compositionOf {
      clip(b) { trim(FrameGrid.frames(BFrom), FrameGrid.frames(BFrom + BFrames)) }
      effects { add(Crop(AspectRatio(16, 9), Fit.Contain)) }
    }

  /** The tape by hand, with the join's tape effect and no band: what reduced motion is meant to be. */
  private fun tapeWithoutABand(firstFrames: Long): Composition =
    compositionOf {
      clip(a) { trim(Duration.ZERO, FrameGrid.frames(firstFrames)) }
      clip(b) {
        trim(FrameGrid.frames(BFrom), FrameGrid.frames(BFrom + Join.HeadFrames))
        fadeIn(Join.Dip)
        effects {
          add(
            Vhs(
              intensity = 0f,
              tape = TapeSpeed.EP,
              seed = look.seed,
              tracking = Tracking.Off,
              settle = TapeSettle(from = 1f, over = Join.head(Join.HeadFrames), easing = Easing.EaseIn),
            ),
          )
        }
      }
      clip(b) { trim(FrameGrid.frames(BFrom + Join.HeadFrames), FrameGrid.frames(BFrom + BFrames)) }
      effects { add(Crop(AspectRatio(16, 9), Fit.Contain)) }
      audioEffects { addAll(look.toAudioEffects()) }
    }

  @Test
  fun join_reducedMotion_isTheTapeEffectWithNoBandAtAll() {
    if (!RenderedMedia.ready()) return
    val firstFrames = 75L
    for (frameOfHead in listOf(0, 10, 20)) {
      val slot = firstFrames.toInt() + frameOfHead
      val without = RenderedMedia.render(tapeWithoutABand(firstFrames), slot)
      val reduced = RenderedMedia.render(tape(firstFrames, rollJoin = false), slot)
      val rolling = RenderedMedia.render(tape(firstFrames), slot)

      assertTrue(reduced.meanAbsDiff(without) < IdenticalWithin, "reduced motion is the join without its band")
      val bandRows = rolling.rowDiffs(without).peakOverMean()
      println("head frame $frameOfHead: the rolling join's rows stand out of the band-less ones by $bandRows")
      assertTrue(bandRows > BandShowsAbove, "the rolling join has a band that the reduced one lacks: $bandRows")
    }
  }

  @Test
  fun join_seam_isTwoConsecutiveSourceFrames() {
    if (!RenderedMedia.ready()) return
    val firstFrames = 75L
    val composition = tape(firstFrames, rollJoin = false)
    val last = (firstFrames + Join.HeadFrames).toInt()

    val before = RenderedMedia.render(composition, last - 1).readNumber()
    val after = RenderedMedia.render(composition, last).readNumber()

    assertEquals(1 to (BFrom + Join.HeadFrames - 1).toInt(), before)
    assertEquals(1 to (BFrom + Join.HeadFrames).toInt(), after)
  }

  @Test
  fun trimmedPart_startsOnItsInPointFrame() {
    if (!RenderedMedia.ready()) return
    val composition = tape(75L)

    assertEquals(0 to 0, RenderedMedia.render(composition, 0).readNumber())
    assertEquals(0 to 74, RenderedMedia.render(composition, 74).readNumber())
    assertEquals(1 to BFrom.toInt(), RenderedMedia.render(composition, 75).readNumber())
  }

  @Test
  fun partsOfDifferentShapes_landInOneFrameSize() {
    if (!RenderedMedia.ready()) return
    val portrait = RenderedMedia.numbered("join-portrait", id = 2, width = ClipHeight, height = ClipWidth)
    for (frame in listOf(PictureRatio(16, 9), PictureRatio(9, 16))) {
      for (order in listOf(listOf(a, portrait), listOf(portrait, a))) {
        val parts = order.mapIndexed { index, source -> part("p$index", source, 0, 60) }
        val composition = factory.create(parts, frame, look)

        val sizes =
          listOf(10, 70, 90, 110).map { slot ->
            RenderedMedia.render(composition, slot).let {
              it.width to
                it.height
            }
          }

        assertEquals(1, sizes.toSet().size, "one size for $frame: $sizes")
        val (width, height) = sizes.first()
        assertEquals(frame.aspect, width.toFloat() / height, 0.02f)
      }
    }
  }

  private companion object {
    const val BFrom = 15L
    const val BFrames = 90L
    const val TopWithin = 0.12
    const val LowerFrom = 0.25
    const val LowerTo = 0.75
    const val LastFrom = 0.55
    const val Exact = 1.0
    const val IdenticalWithin = 0.05
    const val BandShowsAbove = 2.0
    const val SettledBy = 4
  }
}

/** Where the weight of the rows sits, 0 at the top to 1 at the bottom, with the top and bottom edges meeting. */
private fun DoubleArray.bandCentre(): Double {
  var x = 0.0
  var y = 0.0
  forEachIndexed { row, weight ->
    val angle = 2 * PI * (row + 0.5) / size
    x += weight * cos(angle)
    y += weight * sin(angle)
  }
  return (atan2(y, x) / (2 * PI)).let { if (it < 0) it + 1 else it }
}

/** The strongest nine rows' mean over the mean of all of them: a band is a few rows that stand out. */
private fun DoubleArray.peakOverMean(): Double {
  val window = size / 10
  val peak = (0..size - window).maxOf { start -> (start until start + window).sumOf { this[it] } / window }
  return peak / average().coerceAtLeast(Double.MIN_VALUE)
}
