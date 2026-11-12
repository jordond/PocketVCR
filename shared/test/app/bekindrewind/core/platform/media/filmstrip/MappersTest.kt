package app.bekindrewind.core.platform.media.filmstrip

import app.bekindrewind.core.domain.look.TapeSpeed
import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.tape.VideoRef
import dev.jordond.filmstrip.effects.filters.crt.Crt
import dev.jordond.filmstrip.effects.filters.vhs.Vhs
import dev.jordond.filmstrip.media.MediaSink
import dev.jordond.filmstrip.media.MediaSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import dev.jordond.filmstrip.effects.filters.vhs.TapeSpeed as FilmstripTapeSpeed

class MappersTest {
  @Test
  fun toEffects_glassOn_isVhsThenCrt() {
    val effects = VhsLook(wear = 0.25f, tapeSpeed = TapeSpeed.LP, tvGlass = true, seed = 7).toEffects()

    assertEquals(listOf(Vhs(intensity = 0.25f, tape = FilmstripTapeSpeed.LP, seed = 7), Crt()), effects)
  }

  @Test
  fun toEffects_glassOff_isVhsAlone() {
    val effects = VhsLook(tapeSpeed = TapeSpeed.EP, tvGlass = false).toEffects()

    assertEquals(
      listOf(Vhs(intensity = VhsLook.DefaultWear, tape = FilmstripTapeSpeed.EP, seed = VhsLook.DefaultSeed)),
      effects,
    )
  }

  @Test
  fun vhsLook_wearOutsideRange_isRefused() {
    assertFailsWith<IllegalArgumentException> { VhsLook(wear = 1.5f) }
  }

  @Test
  fun toMediaSource_fileAndUri_roundTrip() {
    val file = VideoRef.File("/videos/a.mp4")
    val uri = VideoRef.Uri("content://media/video/42")

    assertEquals(file, file.toMediaSource().toVideoRef())
    assertEquals(uri, uri.toMediaSource().toVideoRef())
  }

  @Test
  fun toVideoRef_bytesAndTemporary_haveNone() {
    assertNull(MediaSource.ofBytes(ByteArray(0)).toVideoRef())
    assertNull(MediaSink.temporary().toVideoRef())
  }
}
