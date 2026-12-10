package com.pocketvcr.core.platform.media.filmstrip

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.look.TapeFormat
import com.pocketvcr.core.model.look.TapeSpeed
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.video.VideoRef
import dev.jordond.filmstrip.effect.EffectSpec
import dev.jordond.filmstrip.effects.color.Saturation
import dev.jordond.filmstrip.effects.filters.camcorder.Camcorder
import dev.jordond.filmstrip.effects.filters.camcorder.ClockStyle
import dev.jordond.filmstrip.effects.filters.camcorder.DateStyle
import dev.jordond.filmstrip.effects.filters.camcorder.OsdCorner
import dev.jordond.filmstrip.effects.filters.camcorder.OsdElement
import dev.jordond.filmstrip.effects.filters.camcorder.TransportMode
import dev.jordond.filmstrip.effects.filters.crt.Crt
import dev.jordond.filmstrip.effects.filters.tape.TapeAudio
import dev.jordond.filmstrip.effects.filters.tape.Wobble
import dev.jordond.filmstrip.effects.filters.vhs.Tracking
import dev.jordond.filmstrip.effects.filters.vhs.Vhs
import dev.jordond.filmstrip.effects.geometry.Crop
import dev.jordond.filmstrip.effects.geometry.Scale
import dev.jordond.filmstrip.geometry.Anchor
import dev.jordond.filmstrip.geometry.Fit
import dev.jordond.filmstrip.media.MediaSink
import dev.jordond.filmstrip.media.MediaSource
import dev.jordond.filmstrip.testing.testDownloadOutput
import dev.jordond.filmstrip.testing.testMediaOutput
import dev.jordond.filmstrip.testing.testObjectUrlOutput
import dev.jordond.filmstrip.testing.testUriOutput
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import dev.jordond.filmstrip.effects.filters.vhs.TapeSpeed as FilmstripTapeSpeed

class MappersTest {
  @Test
  fun toEffects_glassOn_isVhsThenCrt() {
    val effects = VhsLook(wear = 0.25f, tapeSpeed = TapeSpeed.LP, tvGlass = true, seed = 7).toEffects()

    assertEquals(
      listOf(
        Vhs(intensity = 0.25f, tape = FilmstripTapeSpeed.LP, seed = 7, tracking = Tracking.Events(chance = 0.15f)),
        Crt(),
      ),
      effects,
    )
  }

  @Test
  fun toEffects_glassOff_isVhsAlone() {
    val effects = VhsLook(tapeSpeed = TapeSpeed.EP, tvGlass = false).toEffects()

    assertEquals(
      listOf(
        Vhs(
          intensity = VhsLook.DefaultWear,
          tape = FilmstripTapeSpeed.EP,
          seed = VhsLook.DefaultSeed,
          tracking = Tracking.Events(chance = 0.15f),
        ),
      ),
      effects,
    )
  }

  @Test
  fun toEffects_trackingCentred_crossesABandNowAndThen() {
    val tracking =
      VhsLook(tracking = 0f, tvGlass = false)
        .toEffects()
        .filterIsInstance<Vhs>()
        .single()
        .tracking

    val events = assertIs<Tracking.Events>(tracking)
    assertTrue(events.chance > 0f && events.chance < Tracking.DEFAULT_CHANCE)
  }

  @Test
  fun toEffects_trackingOffCentre_rollsABandThatGrowsWithTheError() {
    fun band(tracking: Float) =
      VhsLook(
        tracking = tracking,
        tvGlass = false,
      ).toEffects().filterIsInstance<Vhs>().single().tracking as Tracking.Rolling

    val slight = band(0.1f)
    val full = band(1f)

    assertTrue(full.height > slight.height)
    assertTrue(full.shift > slight.shift)
    assertTrue(full.snow > slight.snow)
    assertEquals(full, band(-1f))
  }

  @Test
  fun toEffects_withAFrame_fitsEveryVideoInItBeforeTheTapeLook() {
    val effects = VhsLook(tvGlass = false).toEffects(frame = PictureRatio(4, 3), frameSize = IntSize(640, 480))

    assertEquals(3, effects.size)
    assertEquals(4f / 3f, (effects[0] as Crop).aspect.value)
    assertEquals(Fit.Contain, (effects[0] as Crop).fit)
    assertEquals(480, (effects[1] as Scale).heightPx)
    assertTrue(effects.last() is Vhs)
  }

  @Test
  fun toEffects_withoutAFrame_leavesTheVideoItsOwnShape() {
    val effects = VhsLook(shape = PictureShape.Square, tvGlass = false).toEffects(frameSize = IntSize(640, 480))

    assertEquals(1, effects.size)
    assertTrue(effects.single() is Vhs)
  }

  @Test
  fun clipCut_eachShape_cropsToItsRatio() {
    val crops =
      PictureShape.entries.associateWith { shape ->
        (clipCut(shape.crop).firstOrNull() as? Crop)?.aspect?.value
      }

    assertEquals(
      mapOf(
        PictureShape.Original to null,
        PictureShape.FourByThree to 4f / 3f,
        PictureShape.Widescreen to 16f / 9f,
        PictureShape.Square to 1f,
        PictureShape.Vertical to 9f / 16f,
      ),
      crops,
    )
  }

  @Test
  fun toAudioEffects_defaultLook_isStereoTapeAudioWithTheLooksSpeedAndSeed() {
    val effects = VhsLook(tapeSpeed = TapeSpeed.LP, seed = 7).toAudioEffects()

    val audio = effects.single() as TapeAudio
    assertFalse(audio.mono)
    assertEquals(1f, audio.intensity)
    assertEquals(FilmstripTapeSpeed.LP, audio.tape)
    assertEquals(7, audio.seed)
  }

  @Test
  fun toAudioEffects_freshTape_stillHasTapeSound() {
    val audio = VhsLook(wear = 0f).toAudioEffects().single() as TapeAudio

    assertEquals(0.7f, audio.bandLimit)
    assertEquals(0.03f, audio.hiss)
    assertEquals(0.7f, audio.wow.depth)
    assertEquals(0.7f, audio.flutter.depth)
  }

  @Test
  fun toAudioEffects_hissOff_dropsOnlyTheHiss() {
    val on = VhsLook(wear = 1f).toAudioEffects().single() as TapeAudio
    val off = VhsLook(wear = 1f, tapeHiss = false).toAudioEffects().single() as TapeAudio

    assertEquals(0f, off.hiss)
    assertEquals(on.bandLimit, off.bandLimit)
    assertEquals(on.wow, off.wow)
    assertEquals(on.flutter, off.flutter)
    assertFalse(off.isInert)
  }

  @Test
  fun toAudioEffects_wornTape_isFullStrength() {
    val effects = VhsLook(wear = 1f, tapeSpeed = TapeSpeed.EP, seed = 3).toAudioEffects()

    assertEquals(
      listOf(
        TapeAudio(
          intensity = 1f,
          tape = FilmstripTapeSpeed.EP,
          seed = 3,
          bandLimit = 1f,
          hiss = 0.1f,
          wow = Wobble(depth = 1f),
          flutter = Wobble(depth = 1f),
          mono = false,
        ),
      ),
      effects,
    )
  }

  @Test
  fun vhsLook_trackingOutsideRange_isRefused() {
    assertFailsWith<IllegalArgumentException> { VhsLook(tracking = -1.5f) }
  }

  @Test
  fun vhsLook_wearOutsideRange_isRefused() {
    assertFailsWith<IllegalArgumentException> { VhsLook(wear = 1.5f) }
  }

  @Test
  fun toMediaSource_fileAndUri_roundTrip() {
    val file = VideoRef.File("/videos/a.mp4")
    val uri = VideoRef.Uri("content://media/video/42")

    assertEquals(file, file.toMediaSource()?.toVideoRef())
    assertEquals(uri, uri.toMediaSource()?.toVideoRef())
  }

  @Test
  fun toMediaSource_assetAndKept_haveNone() {
    assertNull(VideoRef.Kept("a.mp4").toMediaSource())
    assertNull(VideoRef.Asset("ED7AC36B-A150-4C38-BB8C-B6D696F4F2ED/L0/001").toMediaSource())
  }

  @Test
  fun toVideoRef_bytes_hasNone() {
    assertNull(MediaSource.ofBytes(ByteArray(0)).toVideoRef())
  }

  @Test
  fun toVideoRef_writtenFileAndUri_keepTheLocation() {
    assertEquals(VideoRef.File("/filmstrip-testing/a.mp4"), testMediaOutput("a").toVideoRef())
    assertEquals(VideoRef.Uri("content://x"), testUriOutput("content://x").toVideoRef())
  }

  @Test
  fun toVideoRef_browserOutputs_haveNone() {
    assertNull(testObjectUrlOutput().toVideoRef())
    assertNull(testDownloadOutput().toVideoRef())
  }

  @Test
  fun toMediaSink_fileAndUri_keepTheLocation() {
    assertEquals(MediaSink.ofPath("/out/a.mp4"), VideoRef.File("/out/a.mp4").toMediaSink())
    assertEquals(MediaSink.ofUri("blob:x"), VideoRef.Uri("blob:x").toMediaSink())
  }

  @Test
  fun toMediaSink_kept_hasNone() {
    assertNull(VideoRef.Kept("a.mp4").toMediaSink())
  }

  private fun tapeOf(effects: List<EffectSpec>) = effects.filterIsInstance<Vhs>().single()

  @Test
  fun toEffects_everyFormatButVhs_gradesThePictureAndShowsLessOfTheWear() {
    TapeFormat.entries.filter { it != TapeFormat.Vhs }.forEach { format ->
      val effects = VhsLook(wear = 1f, tvGlass = false, format = format).toEffects()

      assertTrue(tapeOf(effects).intensity < 1f, "$format")
      assertTrue(effects.size > 1, "$format")
      assertEquals(effects.last(), tapeOf(effects), "$format")
    }
  }

  @Test
  fun toEffects_vhs_isTheTapeAloneAtTheLooksWear() {
    val effects = VhsLook(wear = 0.6f, tvGlass = false, format = TapeFormat.Vhs).toEffects()

    assertEquals(0.6f, tapeOf(effects).intensity)
    assertEquals(1, effects.size)
  }

  @Test
  fun toEffects_cctv_isGrey() {
    val effects = VhsLook(format = TapeFormat.Cctv).toEffects()

    assertEquals(0f, effects.filterIsInstance<Saturation>().single().factor)
  }

  private fun ownText(format: TapeFormat): List<OsdElement> =
    VhsLook(format = format)
      .toEffects(OnScreenText.PlayAndCounter)
      .filterIsInstance<Camcorder>()
      .single()
      .elements

  @Test
  fun toEffects_withPlayAndCounter_writesEachFormatsOwnText() {
    assertEquals(listOf(OsdElement.Transport(TransportMode.Play), OsdElement.Counter()), ownText(TapeFormat.Vhs))
    assertEquals(
      listOf(OsdElement.Label("BETA", OsdCorner.TopLeft), OsdElement.Counter()),
      ownText(TapeFormat.Betamax),
    )
    assertEquals(listOf(OsdElement.Rec(), OsdElement.Counter()), ownText(TapeFormat.Hi8))
    assertEquals(
      listOf(OsdElement.Label("CAM 01", OsdCorner.TopLeft), OsdElement.Counter(withFrames = true)),
      ownText(TapeFormat.Cctv),
    )
    assertEquals(
      listOf(OsdElement.Label("LIVE", OsdCorner.TopLeft), OsdElement.Label("CH 03", OsdCorner.TopRight)),
      ownText(TapeFormat.Broadcast),
    )
  }

  @Test
  fun leaderText_isEachFormatsOwnLabel() {
    assertEquals(listOf(OsdElement.Transport(TransportMode.Play)), TapeFormat.Vhs.leaderText())
    assertEquals(listOf(OsdElement.Label("BETA", OsdCorner.TopLeft)), TapeFormat.Betamax.leaderText())
    assertEquals(listOf(OsdElement.Rec()), TapeFormat.Hi8.leaderText())
    assertEquals(listOf(OsdElement.Label("CAM 01", OsdCorner.TopLeft)), TapeFormat.Cctv.leaderText())
    assertEquals(listOf(OsdElement.Label("CH 03", OsdCorner.TopRight)), TapeFormat.Broadcast.leaderText())
  }

  @Test
  fun leaderText_isPartOfTheOwnTextForEveryFormat() {
    TapeFormat.entries.forEach { format ->
      assertTrue(ownText(format).containsAll(format.leaderText()), "$format")
    }
  }

  @Test
  fun dateStamp_securityTape_isYearFirstIn24Hours() {
    fun stamp(format: TapeFormat) = VhsLook(format = format).dateStamp(Instant.fromEpochMilliseconds(0)).elements

    assertEquals(
      listOf(OsdElement.Date(DateStyle.YearMonthDay), OsdElement.Clock(ClockStyle.TwentyFourHour)),
      stamp(TapeFormat.Cctv),
    )
    assertEquals(listOf(OsdElement.Date(), OsdElement.Clock()), stamp(TapeFormat.Hi8))
  }

  @Test
  fun vhsLook_storedBeforeFormats_isVhs() {
    val before =
      """{"wear":0.4,"tapeSpeed":"LP","tvGlass":false,"tracking":0.0,""" +
        """"shape":"Original","seed":7}"""

    val look = Json.decodeFromString(VhsLook.serializer(), before)

    assertEquals(TapeFormat.Vhs, look.format)
    assertEquals(look, Json.decodeFromString(VhsLook.serializer(), Json.encodeToString(VhsLook.serializer(), look)))
  }

  @Test
  fun clipCut_withNoSize_anchorsTheCropWhereTheVideoHasIt() {
    val centred = clipCut(PictureShape.Widescreen.crop).single() as Crop
    val slid = clipCut(PictureShape.Widescreen.crop, at = 0.2f).single() as Crop

    assertEquals(Anchor.Center, centred.anchor)
    assertEquals(Anchor(0.2f, 0.2f), slid.anchor)
  }
}
