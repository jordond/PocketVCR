package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.export.ExportFrom
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.look.TapeFormat
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.PictureTurn
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.play.PartToPlay
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.model.tape.wholeVideo
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.testing.playable
import dev.jordond.filmstrip.media.MediaSource
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

private val Video = VideoRef.File("video.mp4")
private val Other = VideoRef.File("other.mp4")
private val Landscape4K = IntSize(3840, 2160)
private val Portrait4K = IntSize(2160, 3840)

/**
 * Covers what decides whether a copy can be 4K: the height its frame keeps and the shorter side of its video.
 */
class ExportLayoutsTest {
  private val compositions = CompositionFactory()
  private val prober = FakeVideoProber()
  private val resolver = VideoSourceResolver { video -> MediaSource.ofPath("/videos/${(video as VideoRef.File).path}") }
  private val layouts =
    ExportLayouts(
      compositions,
      resolver,
      prober,
      RenderedMedia.filmstrip,
      WatermarkOverlays({ null }, prober),
      LeaderFiles({ null }, { null }),
    )

  private fun whole(
    size: IntSize,
    change: (TapePart) -> TapePart = { it },
  ): List<PartToPlay> {
    prober.outcomes[Video] = playable(4.seconds, size)
    return listOf(PartToPlay.original(change(wholeVideo(PartId("p"), Video, 4.seconds))))
  }

  private fun height(
    parts: List<PartToPlay>,
    shape: PictureShape = PictureShape.Original,
    from: ExportFrom = ExportFrom.Originals,
    frame: PictureRatio = PictureRatio(16, 9),
  ): Int? = runBlocking { layouts.frameHeight(parts, frame, from, VhsLook(shape = shape)) }

  private fun shortSide(
    parts: List<PartToPlay>,
    from: ExportFrom = ExportFrom.Originals,
  ): Int? = runBlocking { layouts.wholeVideoShortSide(parts, from) }

  @Test
  fun frameHeight_ofOneWhole4KVideo_isItsOwnAndNotACopys() {
    assertEquals(2160, height(whole(Landscape4K)))
    assertEquals(3840, height(whole(Portrait4K)))
  }

  @Test
  fun frameHeight_ofOneWholePortraitVideoWithEachCroppingShape_isTheCutHeight() {
    val expected =
      mapOf(
        PictureShape.FourByThree to 1620,
        PictureShape.Widescreen to 1215,
        PictureShape.Square to 2160,
        PictureShape.Vertical to 3840,
      )

    assertEquals(expected.keys, PictureShape.entries.filter { it.crop != null }.toSet())
    for ((shape, cut) in expected) assertEquals(cut, height(whole(Portrait4K), shape), "$shape")
  }

  @Test
  fun frameHeight_ofOneWholeVideoTurnedOnItsSide_isTheTurnedHeight() {
    val turned = whole(Landscape4K) { it.copy(turn = PictureTurn(quarters = 1)) }

    assertEquals(3840, height(turned))
    assertEquals(2160, shortSide(turned))
  }

  @Test
  fun wholeVideoShortSide_ofOneWhole4KVideo_is2160EitherWayUp() {
    assertEquals(2160, shortSide(whole(Landscape4K)))
    assertEquals(2160, shortSide(whole(Portrait4K)))
  }

  @Test
  fun wholeVideoShortSide_ofAPortrait1440pVideoOrAScreenRecording_isUnder2160ThoughItIsTaller() {
    val video = whole(IntSize(1440, 2560))
    assertEquals(2560, height(video))
    assertEquals(1440, shortSide(video))

    val recording = whole(IntSize(1179, 2556))
    assertEquals(2556, height(recording))
    assertEquals(1179, shortSide(recording))
  }

  @Test
  fun wholeVideoShortSide_ofAVideoOfNoKnownSize_isUnknown() {
    val parts = listOf(PartToPlay.original(wholeVideo(PartId("p"), Video, 4.seconds)))

    assertNull(shortSide(parts))
    assertNull(height(parts))
  }

  @Test
  fun wholeVideoShortSide_ofAZoomedVideo_isNone() {
    assertNull(shortSide(whole(Landscape4K) { it.copy(zoom = 2f) }))
  }

  @Test
  fun aTapeOfTallScreenRecordings_hasAFrameOver2160TallAndNoWholeVideo() {
    val size = IntSize(1179, 2556)
    prober.outcomes[Video] = playable(4.seconds, size)
    prober.outcomes[Other] = playable(4.seconds, size)
    val parts =
      listOf(Video, Other).mapIndexed { index, video ->
        PartToPlay.original(wholeVideo(PartId("p$index"), video, 4.seconds).copy(displaySize = size))
      }

    val tall = height(parts, from = ExportFrom.Copies, frame = PictureRatio(1179, 2556))

    assertTrue(tall != null && tall > 2160, "the frame is $tall tall")
    assertNull(shortSide(parts, ExportFrom.Copies))
  }

  @Test
  fun compose_aBroadcastLeaderWhoseBarsCannotBeRead_fails() {
    val laid =
      runBlocking {
        layouts.compose(
          whole(Landscape4K),
          PictureRatio(16, 9),
          ExportFrom.Originals,
          VhsLook(format = TapeFormat.Broadcast),
          OnScreenText.Off,
          watermark = false,
          leader = true,
        )
      }

    assertIs<LayoutOutcome.Failed>(laid)
  }

  @Test
  fun compose_aVhsLeaderWhoseClunkCannotBeRead_fails() {
    val laid =
      runBlocking {
        layouts.compose(
          whole(Landscape4K),
          PictureRatio(16, 9),
          ExportFrom.Originals,
          VhsLook(),
          OnScreenText.Off,
          watermark = false,
          leader = true,
        )
      }

    assertIs<LayoutOutcome.Failed>(laid)
  }

  @Test
  fun compose_aSilentBlackLeader_needsNoFile() {
    val laid =
      runBlocking {
        layouts.compose(
          whole(Landscape4K),
          PictureRatio(16, 9),
          ExportFrom.Originals,
          VhsLook(format = TapeFormat.Cctv),
          OnScreenText.Off,
          watermark = false,
          leader = true,
        )
      }

    assertIs<LayoutOutcome.Composed>(laid)
  }
}
