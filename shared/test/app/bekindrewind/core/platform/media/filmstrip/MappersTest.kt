package app.bekindrewind.core.platform.media.filmstrip

import app.bekindrewind.core.domain.look.PictureShape
import app.bekindrewind.core.domain.look.TapeSound
import app.bekindrewind.core.domain.look.TapeSpeed
import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.tape.VideoRef
import dev.jordond.filmstrip.effects.filters.crt.Crt
import dev.jordond.filmstrip.effects.filters.tape.TapeAudio
import dev.jordond.filmstrip.effects.filters.tape.Wobble
import dev.jordond.filmstrip.effects.filters.vhs.Tracking
import dev.jordond.filmstrip.effects.filters.vhs.Vhs
import dev.jordond.filmstrip.effects.geometry.Crop
import dev.jordond.filmstrip.media.MediaSink
import dev.jordond.filmstrip.media.MediaSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import dev.jordond.filmstrip.effects.filters.vhs.TapeSpeed as FilmstripTapeSpeed

class MappersTest {
  @Test
  fun toEffects_glassOn_isVhsThenCrt() {
    val effects = VhsLook(wear = 0.25f, tapeSpeed = TapeSpeed.LP, tvGlass = true, seed = 7).toEffects()

    assertEquals(
      listOf(Vhs(intensity = 0.25f, tape = FilmstripTapeSpeed.LP, seed = 7, tracking = Tracking.Off), Crt()),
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
          tracking = Tracking.Off,
        ),
      ),
      effects,
    )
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
  fun toEffects_fourByThree_cropsBeforeTheTapeLook() {
    val effects = VhsLook(shape = PictureShape.FourByThree, tvGlass = false).toEffects()

    assertEquals(2, effects.size)
    assertEquals(4f / 3f, (effects.first() as Crop).aspect.value)
    assertTrue(effects.last() is Vhs)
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
  fun toAudioEffects_mono_foldsFullyAtAnyWear() {
    listOf(0f, 0.5f, 1f).forEach { wear ->
      val audio = VhsLook(wear = wear, sound = TapeSound.Mono).toAudioEffects().single() as TapeAudio

      assertTrue(audio.mono)
      assertEquals(1f, audio.intensity)
    }
  }

  @Test
  fun toAudioEffects_freshTape_stillHasTapeSound() {
    val audio = VhsLook(wear = 0f).toAudioEffects().single() as TapeAudio

    assertEquals(0.7f, audio.bandLimit)
    assertEquals(0.25f, audio.hiss)
    assertEquals(0.7f, audio.wow.depth)
    assertEquals(0.7f, audio.flutter.depth)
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
          hiss = 0.6f,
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
  fun toVideoRef_bytesAndTemporary_haveNone() {
    assertNull(MediaSource.ofBytes(ByteArray(0)).toVideoRef())
    assertNull(MediaSink.temporary().toVideoRef())
  }

  @Test
  fun toMediaSink_fileAndUri_keepTheLocation() {
    assertEquals(MediaSink.of("/out/a.mp4"), VideoRef.File("/out/a.mp4").toMediaSink())
    assertEquals(MediaSink.ofUri("blob:x"), VideoRef.Uri("blob:x").toMediaSink())
  }

  @Test
  fun toMediaSink_kept_hasNone() {
    assertNull(VideoRef.Kept("a.mp4").toMediaSink())
  }
}
