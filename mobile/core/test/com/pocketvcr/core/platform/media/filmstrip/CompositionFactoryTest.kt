package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.look.TallTube
import com.pocketvcr.core.model.look.TapeSpeed
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.look.WideTube
import com.pocketvcr.core.model.tape.CropCentre
import com.pocketvcr.core.model.tape.FrameGrid
import com.pocketvcr.core.model.tape.NoZoom
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.PictureTurn
import com.pocketvcr.core.model.tape.TapeLimits
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.marks
import com.pocketvcr.core.model.tape.runtime
import com.pocketvcr.core.model.tape.video.VideoRef
import dev.jordond.filmstrip.InternalFilmstripApi
import dev.jordond.filmstrip.edit.outputSlotOf
import dev.jordond.filmstrip.effects.filters.camcorder.Camcorder
import dev.jordond.filmstrip.effects.filters.camcorder.OsdElement
import dev.jordond.filmstrip.effects.filters.camcorder.TransportMode
import dev.jordond.filmstrip.effects.filters.vhs.Tracking
import dev.jordond.filmstrip.effects.filters.vhs.Vhs
import dev.jordond.filmstrip.effects.geometry.Crop
import dev.jordond.filmstrip.effects.geometry.CropRect
import dev.jordond.filmstrip.effects.geometry.Flip
import dev.jordond.filmstrip.effects.geometry.Rotate
import dev.jordond.filmstrip.geometry.Fit
import dev.jordond.filmstrip.geometry.FlipAxis
import dev.jordond.filmstrip.media.FrameRate
import dev.jordond.filmstrip.media.MediaSource
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.microseconds
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private val Fps = FrameRate.of(TapeLimits.FramesPerSecond)

class CompositionFactoryTest {
  private val source = MediaSource.ofPath("/videos/a.mp4")
  private val factory = CompositionFactory()

  private fun part(
    name: String,
    length: Duration = 6.seconds,
    from: Duration? = null,
    to: Duration? = null,
    recordedAt: Instant? = null,
    size: IntSize? = null,
    turn: PictureTurn = PictureTurn.None,
    zoom: Float = NoZoom,
  ) = ResolvedPart(
    TapePart(
      PartId(name),
      VideoRef.File("/videos/$name.mp4"),
      length,
      from,
      to,
      recordedAt,
      ready = true,
      turn = turn,
      zoom = zoom,
      cropAt = if (zoom > NoZoom) 0f else CropCentre,
      cropAcross = if (zoom > NoZoom) 1f else CropCentre,
    ),
    MediaSource.ofPath("/videos/$name.mp4"),
    size?.let(::PlayedSize),
  )

  private fun frames(count: Long) = FrameGrid.frames(count)

  @Test
  fun create_anyLook_putsTapeAudioOnTheComposition() {
    val look = VhsLook(wear = 0.8f, tapeSpeed = TapeSpeed.EP, seed = 5)

    val composition = factory.create(source, look)

    assertEquals(look.toAudioEffects(), composition.audioEffects)
  }

  @Test
  fun create_withDateStamp_putsTheStampOnTheClipUnderTheTape() {
    val composition =
      factory.create(
        source,
        VhsLook(tvGlass = true),
        OnScreenText.DateStamp(Instant.parse("2001-02-03T04:05:06Z")),
      )

    val stamp =
      composition.clips
        .single()
        .effects
        .single() as Camcorder
    assertTrue(stamp.elements.any { it is OsdElement.Date })
    assertTrue(composition.effects.none { it is Camcorder })
  }

  @Test
  fun create_withPlayAndCounter_addsTheCamcorderOverlayAfterTheTape() {
    val effects = factory.create(source, VhsLook(tvGlass = true), OnScreenText.PlayAndCounter).effects

    val overlay = effects.last() as Camcorder
    assertTrue(effects.indexOfFirst { it is Vhs } < effects.lastIndex)
    assertEquals(listOf(OsdElement.Transport(TransportMode.Play), OsdElement.Counter()), overlay.elements)
  }

  @Test
  fun create_withoutText_addsNoOverlay() {
    val composition = factory.create(source, VhsLook())

    assertTrue(composition.effects.none { it is Camcorder })
    assertTrue(
      composition.clips
        .single()
        .effects
        .isEmpty(),
    )
  }

  @Test
  fun create_parts_lastTheRuntimeAndStartAtTheirMarks() {
    val parts =
      listOf(
        part("a", 6.seconds),
        part("b", 10.seconds, from = frames(45), to = frames(255)),
        part("c", 2.seconds + 500.milliseconds, from = frames(30)),
      )

    val composition = factory.create(parts, PictureRatio(16, 9), VhsLook())

    val tapeParts = parts.map { it.part }
    assertEquals(tapeParts.runtime(), composition.duration)
    val starts = mutableListOf<Duration>()
    var cursor = Duration.ZERO
    var next = 0
    parts.forEachIndexed { index, _ ->
      starts += cursor
      val clipsOfPart = if (index == 0) 1 else 2
      repeat(clipsOfPart) { cursor += checkNotNull(composition.clips[next++].duration) }
    }
    assertEquals(tapeParts.marks(), starts)
    assertEquals(composition.clips.size, next)
  }

  @Test
  fun create_laterPart_isAHeadThenTheRestOfTheSameFile() {
    val parts = listOf(part("a"), part("b", from = frames(60), to = frames(150)))

    val clips = factory.create(parts, null, VhsLook()).clips

    assertEquals(3, clips.size)
    val head = clips[1]
    val rest = clips[2]
    assertEquals(frames(60), head.trim?.start)
    assertEquals(frames(90), head.trim?.endExclusive)
    assertEquals(frames(90), rest.trim?.start)
    assertEquals(frames(150), rest.trim?.endExclusive)
    assertEquals(Join.Dip, head.fadeIn)
    assertEquals(Duration.ZERO, rest.fadeIn)
    assertEquals(0, rest.snapWithin.inWholeNanoseconds)
    assertEquals(1, head.effects.size)
    assertTrue(rest.effects.isEmpty())
  }

  @Test
  fun create_firstPart_hasNoJoin() {
    val clips = factory.create(listOf(part("a")), null, VhsLook()).clips

    assertEquals(1, clips.size)
    assertEquals(Duration.ZERO, clips.single().fadeIn)
  }

  @Test
  fun create_aShortPart_joinsOverHalfOfIt() {
    val clips = factory.create(listOf(part("a"), part("b", length = frames(40))), null, VhsLook()).clips

    assertEquals(frames(20), clips[1].duration)
    assertEquals(frames(40) - frames(20), clips[2].duration)
  }

  @Test
  fun create_anEndPastTheFile_isHeldToTheFile() {
    val short = 2.seconds - 400.microseconds
    val clips = factory.create(listOf(part("a", length = short)), null, VhsLook()).clips

    assertEquals(short, clips.single().trim?.endExclusive)
  }

  @Test
  fun create_frame_isTheFirstEffectAndContains() {
    val effects = factory.create(listOf(part("a")), PictureRatio(9, 16), VhsLook()).effects

    val crop = effects.first() as Crop
    assertEquals(Fit.Contain, crop.fit)
    assertEquals(9f / 16f, crop.aspect.value)
  }

  @Test
  fun create_croppedShapeOnATapeOfOne_cutsByAspectAsTheVideoAloneIs() {
    val composition =
      factory.create(
        listOf(part("a", size = IntSize(180, 320))),
        PictureRatio(9, 16),
        VhsLook(shape = PictureShape.Square),
      )

    assertEquals(1f, (composition.effects.first() as Crop).aspect.value)
    val clipCrop =
      composition.clips
        .single()
        .effects
        .first() as Crop
    assertEquals(Fit.Crop, clipCrop.fit)
    assertEquals(1f, clipCrop.aspect.value)
  }

  @Test
  fun create_croppedShapeOnPartsOfOneSize_cutsEachByAspect() {
    val composition =
      factory.create(
        listOf(part("a", size = IntSize(1920, 1080)), part("b", size = IntSize(1920, 1080))),
        PictureRatio(16, 9),
        VhsLook(shape = PictureShape.Vertical),
      )

    assertTrue(composition.clips.all { clip -> clip.effects.first() is Crop })
  }

  @Test
  fun create_croppedShapeOnPartsOfDifferentSizes_cutsEachToWholeEvenPixels() {
    val composition =
      factory.create(
        listOf(part("a", size = IntSize(180, 320)), part("b", size = IntSize(320, 180))),
        PictureRatio(9, 16),
        VhsLook(shape = PictureShape.Square),
      )

    assertEquals(1f, (composition.effects.first() as Crop).aspect.value)
    assertTrue(composition.clips.all { clip -> clip.effects.first() is CropRect })
  }

  @Test
  fun create_aTurnedAndMirroredPart_turnsItsClipsCounterClockwiseAndMirrorsThem() {
    val turn = PictureTurn(quarters = 1, mirrored = true)

    val composition =
      factory.create(listOf(part("a"), part("b", turn = turn)), PictureRatio(16, 9), VhsLook())

    assertTrue(
      composition.clips
        .first()
        .effects
        .none { it is Rotate || it is Flip },
    )
    composition.clips.drop(1).forEach { clip ->
      assertEquals(
        270,
        clip.effects
          .filterIsInstance<Rotate>()
          .single()
          .degrees,
      )
      assertEquals(
        FlipAxis.Horizontal,
        clip.effects
          .filterIsInstance<Flip>()
          .single()
          .axis,
      )
    }
  }

  @Test
  fun create_croppedShapeWithAPartTurnedOntoItsSide_cutsItFromItsTurnedSize() {
    val size = IntSize(320, 180)

    val composition =
      factory.create(
        listOf(part("a", size = size), part("b", size = size, turn = PictureTurn(quarters = 1))),
        PictureRatio(16, 9),
        VhsLook(shape = PictureShape.Square),
      )

    // Two files of one size are cut by aspect, and a turn makes them differ, so each is cut to whole pixels.
    val cuts =
      composition.clips.map { clip ->
        clip.effects
          .filterIsInstance<CropRect>()
          .single()
          .rect
      }
    assertEquals(cutRegion(size, PictureRatio(1, 1))!!.toRect(size), cuts.first())
    val turned = IntSize(180, 320)
    assertEquals(cutRegion(turned, PictureRatio(1, 1))!!.toRect(turned), cuts.last())
  }

  @Test
  fun create_aZoomedPartAmongPartsOfOneSize_cutsEveryPartToWholePixelsAndTheZoomedOneCloser() {
    val size = IntSize(320, 180)
    val ratio = PictureRatio(1, 1)

    val composition =
      factory.create(
        listOf(part("a", size = size), part("b", size = size, zoom = 2f)),
        PictureRatio(16, 9),
        VhsLook(shape = PictureShape.Square),
      )

    val cuts =
      composition.clips.map { clip ->
        clip.effects
          .filterIsInstance<CropRect>()
          .single()
          .rect
      }
    assertEquals(cutRegion(size, ratio)!!.toRect(size), cuts.first())
    assertEquals(cutRegion(size, ratio, at = 0f, across = 1f, zoom = 2f)!!.toRect(size), cuts.last())
  }

  @Test
  fun create_aZoomedPartWhereNoShapeIsCut_cutsItToItsOwnShapeAndLeavesTheRest() {
    val size = IntSize(320, 180)

    val composition =
      factory.create(listOf(part("a", size = size), part("b", size = size, zoom = 2f)), PictureRatio(16, 9), VhsLook())

    assertTrue(
      composition.clips
        .first()
        .effects
        .none { it is Crop || it is CropRect },
    )
    val cut =
      composition.clips
        .last()
        .effects
        .filterIsInstance<CropRect>()
        .single()
    assertEquals(zoomRegion(size, 2f, at = 0f, across = 1f)!!.toRect(size), cut.rect)
  }

  @Test
  fun create_aZoomedPartOfNoKnownSize_isCutAsOneNotZoomed() {
    val composition =
      factory.create(
        listOf(part("a", zoom = 2f)),
        PictureRatio(16, 9),
        VhsLook(shape = PictureShape.Square),
      )

    assertTrue(composition.clips.all { clip -> clip.effects.single() is Crop })
  }

  @Test
  fun clipOf_aTurn_turnsTheClip() {
    val clip = factory.clipOf(source, turn = PictureTurn(quarters = 2)).clips.single()

    assertEquals(180, (clip.effects.single() as Rotate).degrees)
  }

  @Test
  fun create_croppedShapeWithOnePartOfNoKnownSize_cutsNoClipAndFitsThePicturesInTheShape() {
    val composition =
      factory.create(
        listOf(part("a", size = IntSize(180, 320)), part("b")),
        PictureRatio(9, 16),
        VhsLook(shape = PictureShape.Square),
      )

    assertEquals(1f, (composition.effects.first() as Crop).aspect.value)
    assertTrue(composition.clips.all { clip -> clip.effects.none { it is Crop || it is CropRect } })
  }

  @Test
  fun create_screenCrop_cutsEveryClipToTheScreenInPlaceOfTheShape() {
    val composition =
      factory.create(
        listOf(part("a", size = IntSize(180, 320)), part("b", size = IntSize(180, 320))),
        PictureRatio(9, 16),
        VhsLook(shape = PictureShape.Square),
        screenCrop = TallTube,
      )

    assertEquals(TallTube.aspect, (composition.effects.first() as Crop).aspect.value)
    val cuts = composition.clips.map { clip -> clip.effects.filterIsInstance<Crop>().single() }
    assertTrue(cuts.all { it.fit == Fit.Crop && it.aspect.value == TallTube.aspect })
  }

  @Test
  fun create_screenCropOnPartsOfDifferentSizes_cutsEachToWholeEvenPixelsOfTheScreen() {
    val composition =
      factory.create(
        listOf(part("a", size = IntSize(180, 320)), part("b", size = IntSize(320, 180))),
        PictureRatio(9, 16),
        VhsLook(),
        screenCrop = WideTube,
      )

    assertEquals(WideTube.aspect, (composition.effects.first() as Crop).aspect.value, absoluteTolerance = 0.01f)
    assertTrue(composition.clips.all { clip -> clip.effects.first() is CropRect })
  }

  @Test
  fun create_theSamePartsWithNoScreenCrop_asACopyIsLaid_areNotCut() {
    val parts = listOf(part("a", size = IntSize(180, 320)), part("b", size = IntSize(320, 180)))

    val copy = factory.create(parts, PictureRatio(9, 16), VhsLook(), OnScreenText.PlayAndCounter, rollJoin = true)

    assertEquals(9f / 16f, (copy.effects.first() as Crop).aspect.value, absoluteTolerance = 0.01f)
    assertTrue(copy.clips.all { clip -> clip.effects.none { it is Crop || it is CropRect } })
  }

  @Test
  fun create_screenCropOnATapeThatCannotBeCut_playsAsItDoesWithoutIt() {
    val parts = listOf(part("a", size = IntSize(180, 320)), part("b"))
    val look = VhsLook(shape = PictureShape.Square)

    val zoomed = factory.create(parts, PictureRatio(9, 16), look, screenCrop = TallTube)

    assertEquals(factory.create(parts, PictureRatio(9, 16), look).effects, zoomed.effects)
    assertTrue(zoomed.clips.all { clip -> clip.effects.none { it is Crop || it is CropRect } })
  }

  @Test
  fun create_noFrame_leavesTheShape() {
    assertTrue(factory.create(listOf(part("a")), null, VhsLook()).effects.none { it is Crop })
  }

  @Test
  fun create_dateStamp_startsEachPartWhereItsFramesWere() {
    val recorded = Instant.parse("2020-05-05T10:00:00Z")
    val added = Instant.parse("2024-01-01T08:00:00Z")
    val parts =
      listOf(
        part("a", recordedAt = recorded),
        part("b", from = frames(60), to = frames(150), recordedAt = recorded),
        part("c"),
      )
    val clips = factory.create(parts, null, VhsLook(), OnScreenText.DateStamp(added)).clips

    fun stampOf(index: Int): Camcorder = clips[index].effects.filterIsInstance<Camcorder>().single()
    // a begins the tape: its own date. b (clips 2 and 3) begins 6 s in, at 2 s of its video; c has no date.
    val aStart = stampOf(0).recordedAt
    assertEquals(recorded.toRecordedAt(), aStart)
    assertEquals((recorded + 2.seconds - 6.seconds).toRecordedAt(), stampOf(1).recordedAt)
    assertEquals(stampOf(1).recordedAt, stampOf(2).recordedAt)
    assertEquals((added - 9.seconds).toRecordedAt(), stampOf(3).recordedAt)
  }

  @Test
  fun create_tapeOfOne_stampsTheDayItWasGiven() {
    val added = Instant.parse("2024-01-01T08:00:00Z")

    val stamp =
      factory
        .create(
          listOf(part("a")),
          null,
          VhsLook(),
          OnScreenText.DateStamp(added),
        ).clips
        .single()
        .effects
        .single()

    assertEquals(added.toRecordedAt(), (stamp as Camcorder).recordedAt)
  }

  @Test
  fun create_oneWholeVideoWithItsOwnDate_stampsItsDateAndNotTheOneItWasGiven() {
    val recorded = Instant.parse("2020-05-05T10:00:00Z")
    val tapes = Instant.parse("2019-03-03T09:00:00Z")
    val video = part("b", recordedAt = recorded).part

    val stamp =
      factory
        .create(source, VhsLook(), OnScreenText.DateStamp(tapes), part = video)
        .clips
        .single()
        .effects
        .filterIsInstance<Camcorder>()
        .single()

    assertEquals(recorded.toRecordedAt(), stamp.recordedAt)
  }

  @Test
  fun create_oneWholeVideoWithNoDate_stampsTheDayItWasGiven() {
    val added = Instant.parse("2024-01-01T08:00:00Z")

    val stamp =
      factory
        .create(source, VhsLook(), OnScreenText.DateStamp(added), part = part("b").part)
        .clips
        .single()
        .effects
        .filterIsInstance<Camcorder>()
        .single()

    assertEquals(added.toRecordedAt(), stamp.recordedAt)
  }

  @Test
  fun join_reducedMotion_hasNoBand() {
    val rolling = Join.look(30, seed = 1, rolls = true).single() as Vhs
    val still = Join.look(30, seed = 1, rolls = false).single() as Vhs

    assertIs<Tracking.Rolling>(rolling.tracking)
    assertEquals(Tracking.Off, still.tracking)
    assertNull((still.tracking as? Tracking.Rolling))
  }

  @Test
  fun create_aPartStartingOnAHalfSecond_roundsItsClockToTheNearestSecond() {
    val recorded = Instant.parse("2020-05-05T10:00:00Z")
    val parts = listOf(part("a", length = frames(75).plus(1.milliseconds)), part("b", recordedAt = recorded))

    val clips = factory.create(parts, null, VhsLook(), OnScreenText.DateStamp(recorded)).clips

    val stamp = clips[1].effects.filterIsInstance<Camcorder>().single()
    assertEquals((recorded - 3.seconds).toRecordedAt(), stamp.recordedAt)
  }

  @OptIn(InternalFilmstripApi::class)
  @Test
  fun create_randomTapes_slotsAreTheRuntimeAndEachPartStartsAtItsMark() {
    val random = Random(RandomSeed)
    repeat(RandomTapes) { round ->
      val playing =
        List(random.nextInt(2, 13)) { index ->
          val length = random.nextLong(3_000, 20_000).milliseconds
          val total = FrameGrid.floor(length)
          val totalFrames = FrameGrid.frameCount(total)
          val fromFrames = if (random.nextBoolean()) random.nextLong(0, totalFrames - 60) else 0L
          val toFrames = if (random.nextBoolean()) random.nextLong(fromFrames + 60, totalFrames + 1) else null
          part(
            "p$index",
            length,
            from = frames(fromFrames).takeIf { fromFrames > 0 },
            to = toFrames?.let(::frames),
          )
        }
      val tape = playing.map { it.part }
      val clips = factory.create(playing, null, VhsLook()).clips

      var cursor = Duration.ZERO
      var next = 0
      val starts =
        playing.mapIndexed { index, _ ->
          outputSlotOf(cursor, Fps).also {
            repeat(if (index == 0) 1 else 2) { cursor += checkNotNull(clips[next++].duration) }
          }
        }
      assertEquals(tape.marks().map { outputSlotOf(it, Fps) }, starts, "tape $round")
      assertEquals(
        outputSlotOf(tape.runtime(), Fps),
        outputSlotOf(cursor, Fps),
        "tape $round",
      )
    }
  }

  private fun Instant.toRecordedAt() = VhsLook().dateStamp(this).recordedAt
}

private const val RandomSeed = 20261116
private const val RandomTapes = 3000
