package app.bekindrewind.core.platform.media.filmstrip

import app.bekindrewind.core.domain.look.TapeSound
import app.bekindrewind.core.domain.look.TapeSpeed
import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.platform.media.OnScreenText
import dev.jordond.filmstrip.effects.filters.camcorder.Camcorder
import dev.jordond.filmstrip.effects.filters.camcorder.OsdElement
import dev.jordond.filmstrip.effects.filters.camcorder.TransportMode
import dev.jordond.filmstrip.effects.filters.vhs.Vhs
import dev.jordond.filmstrip.media.MediaSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

class CompositionFactoryTest {
  @Test
  fun create_anyLook_putsTapeAudioOnTheComposition() {
    val look = VhsLook(wear = 0.8f, tapeSpeed = TapeSpeed.EP, seed = 5, sound = TapeSound.Mono)

    val composition = CompositionFactory().create(MediaSource.of("/videos/a.mp4"), look)

    assertEquals(look.toAudioEffects(), composition.audioEffects)
  }

  @Test
  fun create_withDateStamp_addsTheCamcorderOverlay() {
    val look = VhsLook(tvGlass = true)
    val at = Instant.parse("2001-02-03T04:05:06Z")

    val effects = CompositionFactory().create(MediaSource.of("/videos/a.mp4"), look, OnScreenText.DateStamp(at)).effects

    val stampIndex = effects.indexOfFirst { it is Camcorder }
    assertTrue(stampIndex in 0 until effects.indexOfFirst { it is Vhs })
    assertTrue((effects[stampIndex] as Camcorder).elements.any { it is OsdElement.Date })
  }

  @Test
  fun create_withPlayAndCounter_addsTheCamcorderOverlay() {
    val look = VhsLook(tvGlass = true)

    val effects =
      CompositionFactory()
        .create(
          MediaSource.of("/videos/a.mp4"),
          look,
          OnScreenText.PlayAndCounter,
        ).effects

    val overlay = effects.last() as Camcorder
    assertTrue(effects.indexOfFirst { it is Vhs } < effects.lastIndex)
    assertEquals(
      listOf(OsdElement.Transport(TransportMode.Play), OsdElement.Counter()),
      overlay.elements,
    )
  }

  @Test
  fun create_withoutText_addsNoOverlay() {
    val effects = CompositionFactory().create(MediaSource.of("/videos/a.mp4"), VhsLook()).effects

    assertTrue(effects.none { it is Camcorder })
  }
}
