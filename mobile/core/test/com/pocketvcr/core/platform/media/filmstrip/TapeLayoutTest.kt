package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.export.TapeLeader
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.look.TallTube
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.look.WideTube
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.play.PartToPlay
import com.pocketvcr.core.model.tape.play.PlayedFile
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.VideoProber
import com.pocketvcr.core.platform.motion.FakeReducedMotion
import com.pocketvcr.testing.playable
import dev.jordond.filmstrip.ExperimentalFilmstripApi
import dev.jordond.filmstrip.edit.Composition
import dev.jordond.filmstrip.effects.filters.vhs.Tracking
import dev.jordond.filmstrip.effects.filters.vhs.Vhs
import dev.jordond.filmstrip.effects.geometry.Crop
import dev.jordond.filmstrip.effects.geometry.CropRect
import dev.jordond.filmstrip.effects.geometry.Scale
import dev.jordond.filmstrip.media.MediaSource
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class TapeLayoutTest {
  private val resolved = mutableListOf<String>()
  private val unreachable = mutableSetOf<String>()
  private val sizes = mutableMapOf<String, IntSize>()
  private val reducedMotion = FakeReducedMotion()
  private val probed = mutableListOf<String>()
  private var probeBehaviour: suspend (String) -> Unit = {}
  private var sourceSize: IntSize? = null
  private var sourceProbed = 0

  private val layout =
    TapeLayout(
      CompositionFactory(),
      { video ->
        val name = (video as VideoRef.File).path
        resolved += name
        if (name in unreachable) null else MediaSource.ofPath("/videos/$name.mp4")
      },
      object : VideoProber {
        override suspend fun probe(video: VideoRef): ProbeOutcome {
          probed += (video as VideoRef.File).path
          probeBehaviour(video.path)
          val size = sizes[video.path] ?: return ProbeOutcome.Unplayable(MediaError.Unreadable)
          return playable(6.seconds, size)
        }
      },
      {
        sourceProbed++
        sourceSize
      },
      reducedMotion,
    )

  private suspend fun load(
    tapeParts: List<TapePart>,
    files: Map<PartId, PlayedFile> = emptyMap(),
  ): MediaError? =
    layout.load(
      tapeParts.map { part ->
        when (val file = files[part.id] ?: PlayedFile.Original) {
          PlayedFile.Original -> PartToPlay.original(part)
          is PlayedFile.Copy -> PartToPlay.copy(part, part.video, file.size, part.sourceLength)
        }
      },
      frame,
    )

  private fun part(name: String) =
    TapePart(PartId(name), VideoRef.File(name), 6.seconds, from = null, to = null, recordedAt = null, ready = true)

  private val frame = PictureRatio(16, 9)

  @Test
  fun load_severalParts_laysThemOutAsOneTape() =
    runTest {
      assertNull(load(listOf(part("a"), part("b"), part("c"))))

      val composition = checkNotNull(layout.compose(VhsLook()))
      assertEquals(5, composition.clips.size)
      assertEquals(18.seconds, composition.duration)
    }

  @Test
  fun load_withSizes_scalesTheFrameToTheLargestPart() =
    runTest {
      sizes["a"] = IntSize(160, 90)
      sizes["b"] = IntSize(640, 480)

      load(listOf(part("a"), part("b")))

      val scale = checkNotNull(layout.compose(VhsLook())).effects.filterIsInstance<Scale>().single()
      assertEquals(480, scale.heightPx)
    }

  @Test
  fun load_aPartThatCannotBeReached_failsAtTheFirstAndHoldsNothing() =
    runTest {
      unreachable += "b"

      val error = load(listOf(part("a"), part("b"), part("c")))

      assertEquals(MediaError.Unreadable, error)
      assertEquals(listOf("a", "b"), resolved)
      assertNull(layout.compose(VhsLook()))
    }

  @Test
  fun compose_afterAFailedLoad_playsNothingOfTheEarlierTape() =
    runTest {
      load(listOf(part("a")))
      unreachable += "z"

      load(listOf(part("a"), part("z")))

      assertNull(layout.compose(VhsLook()))
    }

  @Test
  fun compose_again_doesNotResolveAgain() =
    runTest {
      load(listOf(part("a"), part("b")))

      layout.compose(VhsLook())
      layout.compose(VhsLook(wear = 0.1f))

      assertEquals(listOf("a", "b"), resolved)
    }

  @Test
  fun compose_reducedMotion_isReadEachTimeAndTakesTheRollOutOfTheJoin() =
    runTest {
      load(listOf(part("a"), part("b")))

      fun tracking() = (checkNotNull(layout.compose(VhsLook())).clips[1].effects.single() as Vhs).tracking

      assertIs<Tracking.Rolling>(tracking())
      reducedMotion.enabled.value = true
      assertEquals(Tracking.Off, tracking())
      reducedMotion.enabled.value = false
      assertIs<Tracking.Rolling>(tracking())
    }

  @Test
  fun load_noParts_isUnreadable() =
    runTest {
      assertEquals(MediaError.Unreadable, load(emptyList()))
    }

  @Test
  fun load_partsThatCarryTheirSize_makeNoProbe() =
    runTest {
      val sized =
        listOf(part("a").copy(displaySize = IntSize(160, 90)), part("b").copy(displaySize = IntSize(640, 480)))

      load(sized)

      assertEquals(emptyList(), probed)
      assertEquals(
        480,
        checkNotNull(layout.compose(VhsLook()))
          .effects
          .filterIsInstance<Scale>()
          .single()
          .heightPx,
      )
    }

  @Test
  fun load_aPartWithoutASize_isProbedAlone() =
    runTest {
      sizes["b"] = IntSize(640, 480)

      load(listOf(part("a").copy(displaySize = IntSize(160, 90)), part("b")))

      assertEquals(listOf("b"), probed)
    }

  @Test
  fun load_aProberThatThrows_leavesTheSizeUnknownAndLoads() =
    runTest {
      probeBehaviour = { error("the provider failed") }

      assertNull(load(listOf(part("a"), part("b"))))

      assertEquals(0, checkNotNull(layout.compose(VhsLook())).effects.count { it is Scale })
    }

  @Test
  fun load_cancelledWhileProbing_holdsNothing() =
    runTest {
      probeBehaviour = { awaitCancellation() }
      val loading = launch(start = CoroutineStart.UNDISPATCHED) { load(listOf(part("a"))) }

      loading.cancelAndJoin()

      assertTrue(loading.isCancelled)
      assertNull(layout.compose(VhsLook()))
    }

  private fun compose(shape: PictureShape) = checkNotNull(layout.compose(VhsLook(shape = shape)))

  @Test
  fun load_aCopyWithItsSize_isCutInTheCopyAndNotTheOriginal() =
    runTest {
      val original = part("a").copy(displaySize = IntSize(3840, 2160))
      val other = part("b").copy(displaySize = IntSize(1280, 720))

      load(listOf(original, other), mapOf(original.id to PlayedFile.Copy(IntSize(1920, 1080))))

      val rect =
        compose(PictureShape.Vertical)
          .clips
          .first()
          .effects
          .filterIsInstance<CropRect>()
          .single()
          .rect
      // A 9:16 cut of the 1920x1080 copy is 594x1056 at 662, not the 1622 the 3840 pixel original would give.
      assertEquals(662f / 1920, rect.left)
      assertEquals(12f / 1080, rect.top)
      assertEquals(emptyList(), probed)
    }

  @Test
  fun load_aCopyWithNoSize_isProbedAndTheStoredSizeOfTheOriginalIsNotUsed() =
    runTest {
      val original = part("a").copy(displaySize = IntSize(3840, 2160))
      val other = part("b").copy(displaySize = IntSize(1280, 720))
      sizes["a"] = IntSize(1920, 1080)

      load(listOf(original, other), mapOf(original.id to PlayedFile.Copy(size = null)))

      assertEquals(listOf("a"), probed)
      assertEquals(
        662f / 1920,
        compose(PictureShape.Vertical)
          .clips
          .first()
          .effects
          .filterIsInstance<CropRect>()
          .single()
          .rect.left,
      )
    }

  @Test
  fun load_aProbeThatGivesNothing_readsTheResolvedSourceOnceMore() =
    runTest {
      sourceSize = IntSize(640, 480)

      load(listOf(part("a")))

      assertEquals(listOf("a"), probed)
      assertEquals(1, sourceProbed)
      assertEquals(1, checkNotNull(layout.compose(VhsLook())).effects.count { it is Scale })
    }

  @Test
  fun load_aProbeThatThrowsAndASourceThatGivesNothing_leavesTheSizeUnknown() =
    runTest {
      probeBehaviour = { error("the provider failed") }

      assertNull(load(listOf(part("a"))))

      assertEquals(1, sourceProbed)
      assertEquals(0, checkNotNull(layout.compose(VhsLook())).effects.count { it is Scale })
    }

  @Test
  fun slide_aLoadedPart_cutsItFromItsNewPlaceUnderTheSameLook() =
    runTest {
      val first = part("a").copy(displaySize = IntSize(1920, 1080))
      val other = part("b").copy(displaySize = IntSize(1280, 720))
      load(listOf(first, other))
      compose(PictureShape.Vertical)

      val slid = checkNotNull(layout.slide(mapOf(first.id to 0f)))

      val rects =
        slid.clips.map { clip ->
          clip.effects
            .filterIsInstance<CropRect>()
            .single()
            .rect.left
        }
      assertEquals(0f, rects.first())
      // The other video keeps the middle of its picture: a 9:16 cut of 1280x720 is 396x704 and begins at 442.
      assertEquals(442f / 1280, rects.last())
    }

  @Test
  fun slide_toWhereThePartAlreadyIs_laysNothing() =
    runTest {
      val first = part("a").copy(displaySize = IntSize(1920, 1080))
      load(listOf(first))
      compose(PictureShape.Vertical)

      assertNull(layout.slide(mapOf(first.id to first.cropAt)))
    }

  private fun cutsOf(composition: Composition): List<Crop> =
    composition.clips.map { clip -> clip.effects.filterIsInstance<Crop>().single() }

  @Test
  fun setScreenCrop_aLoadedTape_laysItAgainCutToTheScreenUnderTheSameLook() =
    runTest {
      load(listOf(part("a").copy(displaySize = IntSize(1920, 1080))))
      val look = VhsLook(wear = 0.3f, shape = PictureShape.Vertical)
      layout.compose(look)

      val zoomed = checkNotNull(layout.setScreenCrop(TallTube))

      assertEquals(listOf(TallTube.aspect), cutsOf(zoomed).map { it.aspect.value })
      assertEquals(
        0.3f,
        zoomed.effects
          .filterIsInstance<Vhs>()
          .single()
          .intensity,
      )
    }

  @Test
  fun setScreenCrop_toNothing_laysTheTapeInTheLooksShapeAgain() =
    runTest {
      load(listOf(part("a").copy(displaySize = IntSize(1920, 1080))))
      layout.compose(VhsLook())
      layout.setScreenCrop(WideTube)

      val fitted = checkNotNull(layout.setScreenCrop(null))

      assertTrue(
        fitted.clips
          .single()
          .effects
          .none { it is Crop },
      )
    }

  @Test
  fun setScreenCrop_theRatioAlreadyHeld_laysNothing() =
    runTest {
      load(listOf(part("a")))
      layout.compose(VhsLook())
      layout.setScreenCrop(WideTube)

      assertNull(layout.setScreenCrop(WideTube))
    }

  @Test
  fun setScreenCrop_withNoTapeLoaded_isKeptForTheNextTape() =
    runTest {
      assertNull(layout.setScreenCrop(TallTube))

      load(listOf(part("a").copy(displaySize = IntSize(1920, 1080))))

      assertEquals(listOf(TallTube.aspect), cutsOf(checkNotNull(layout.compose(VhsLook()))).map { it.aspect.value })
    }

  @Test
  fun clear_leavesTheScreenCropForTheNextTape() =
    runTest {
      load(listOf(part("a")))
      layout.compose(VhsLook())
      layout.setScreenCrop(TallTube)

      layout.clear()
      load(listOf(part("b")))

      assertEquals(listOf(TallTube.aspect), cutsOf(checkNotNull(layout.compose(VhsLook()))).map { it.aspect.value })
    }

  @Test
  fun slide_underAScreenCrop_movesTheCutOfTheScreen() =
    runTest {
      val first = part("a").copy(displaySize = IntSize(1920, 1080))
      val other = part("b").copy(displaySize = IntSize(1280, 720))
      load(listOf(first, other))
      layout.compose(VhsLook())
      layout.setScreenCrop(TallTube)

      val slid = checkNotNull(layout.slide(mapOf(first.id to 0f)))

      val lefts =
        slid.clips.map { clip ->
          clip.effects
            .filterIsInstance<CropRect>()
            .single()
            .rect.left
        }
      assertEquals(0f, lefts.first())
      // The other video keeps the middle of its picture: a 3:4 cut of 1280x720 is 540x720 and begins at 370.
      assertEquals(370f / 1280, lefts.last())
    }

  @Test
  fun composeForExport_underAScreenCrop_isNotCutToTheScreen() =
    runTest {
      load(listOf(part("a").copy(displaySize = IntSize(1920, 1080))))
      layout.compose(VhsLook())
      layout.setScreenCrop(TallTube)

      val copy = checkNotNull(layout.composeForExport(VhsLook(), OnScreenText.Off, watermark = null, leader = null))

      assertTrue(copy.clips.all { clip -> clip.effects.none { it is Crop || it is CropRect } })
      assertEquals(
        1080,
        copy.effects
          .filterIsInstance<Scale>()
          .single()
          .heightPx,
      )
      assertEquals(1080, layout.frameHeight(VhsLook()))
    }

  @OptIn(ExperimentalFilmstripApi::class)
  @Test
  fun compose_forThePlayer_hasNoLeaderAndACopyWithOneDoes() =
    runTest {
      load(listOf(part("a").copy(displaySize = IntSize(1920, 1080)), part("b")))

      val played = checkNotNull(layout.compose(VhsLook()))
      val copy =
        checkNotNull(
          layout.composeForExport(
            VhsLook(),
            OnScreenText.Off,
            watermark = null,
            leader = LeaderMedia(clunk = byteArrayOf(1)),
          ),
        )

      assertTrue(played.clips.none { it.source is MediaSource.Solid })
      assertIs<MediaSource.Solid>(copy.clips.first().source)
      assertEquals(played.duration?.plus(TapeLeader.Length), copy.tracks.first().duration)
    }
}
