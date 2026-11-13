package app.bekindrewind.feature.deck.ui

import app.bekindrewind.core.domain.deck.DeckButton
import app.bekindrewind.core.domain.deck.Settle
import app.bekindrewind.core.domain.deck.Transport
import app.bekindrewind.core.domain.look.TapeSpeed
import app.bekindrewind.feature.deck.ui.components.Tube
import app.bekindrewind.feature.deck.ui.components.pictureNoise
import app.bekindrewind.ui.components.NoiseBars
import app.bekindrewind.ui.components.TransportButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration

class PlayerPictureTest {
  private fun tube(
    transport: Transport,
    frameShown: Boolean = true,
    failed: Boolean = false,
    settle: Settle? = null,
  ) = Tube(
    transport = transport,
    loaded = transport != Transport.Empty && transport != Transport.Loading,
    failed = failed,
    readout = "0:00:00",
    tapeSpeed = TapeSpeed.SP,
    osdVisible = false,
    displayAlways = false,
    speedShown = false,
    frameShown = frameShown,
    searchRate = null,
    settle = settle,
    settleLength = Duration.ZERO,
    settleStartedAt = null,
    tracking = 0f,
    trackingShown = false,
    wear = 0f,
    noise = null,
  )

  @Test
  fun showsPicture_stoppedWithAFrame_isThePictureAndNotBlue() {
    assertTrue(tube(Transport.Stopped).showsPicture)
  }

  @Test
  fun showsPicture_stoppedBeforeTheFirstFrame_staysBlueToAvoidABlackFlash() {
    assertFalse(tube(Transport.Stopped, frameShown = false).showsPicture)
  }

  @Test
  fun showsPicture_whileWindingAtFullSpeed_isBlue() {
    assertFalse(tube(Transport.Rewind).showsPicture)
    assertFalse(tube(Transport.FastForward).showsPicture)
  }

  @Test
  fun showsPicture_emptyLoadingEjectingOrFailed_isBlue() {
    listOf(Transport.Empty, Transport.Loading, Transport.Ejecting).forEach { assertFalse(tube(it).showsPicture, "$it") }
    assertFalse(tube(Transport.Playing, failed = true).showsPicture)
  }

  @Test
  fun showsPicture_playPauseAndSearch_isThePicture() {
    listOf(Transport.Playing, Transport.Paused, Transport.Cue, Transport.Review).forEach {
      assertTrue(tube(it).showsPicture, "$it")
    }
  }

  @Test
  fun lockingIn_onlyWhenPlayLocksIn() {
    assertTrue(tube(Transport.Playing, settle = Settle.LockIn).lockingIn)
    assertFalse(tube(Transport.Playing).lockingIn)
    assertFalse(tube(Transport.Playing, settle = Settle.Search).lockingIn)
  }

  @Test
  fun headSwitching_inPlayOnly() {
    assertTrue(tube(Transport.Playing).headSwitching)
    assertFalse(tube(Transport.Paused).headSwitching)
    assertFalse(tube(Transport.Stopped).headSwitching)
  }

  @Test
  fun pictureNoise_playLockingIn_rollsBarsOff() {
    assertEquals(NoiseBars.LockIn, pictureNoise(Transport.Playing, null, Settle.LockIn))
  }

  @Test
  fun pictureNoise_leavingSearchForPauseOrStop_scrambles() {
    assertEquals(NoiseBars.Scramble, pictureNoise(Transport.Paused, null, Settle.Search))
    assertEquals(NoiseBars.Scramble, pictureNoise(Transport.Stopped, null, Settle.Search))
    assertEquals(NoiseBars.Scramble, pictureNoise(Transport.Playing, null, Settle.Search))
  }

  @Test
  fun pictureNoise_stoppedAtRest_hasNone() {
    assertNull(pictureNoise(Transport.Stopped, null, null))
  }

  @Test
  fun pictureNoise_whileWinding_hasNone() {
    assertNull(pictureNoise(Transport.Rewind, null, Settle.Search))
  }

  @Test
  fun pictureNoise_pausedAtRest_isThePauseBar() {
    assertNotNull(pictureNoise(Transport.Paused, null, null))
  }

  @Test
  fun activeButton_stopped_latchesNothing() {
    assertNull(Transport.Stopped.activeButton)
  }

  @Test
  fun activeButton_playingOrPaused_latchesTheOnePlayKey() {
    assertEquals(TransportButton.PlayPause, Transport.Playing.activeButton)
    assertEquals(TransportButton.PlayPause, Transport.Paused.activeButton)
  }

  @Test
  fun transportButton_stopAndEject_haveNoKey() {
    assertNull(DeckButton.Stop.transportButton)
    assertNull(DeckButton.Eject.transportButton)
    assertEquals(TransportButton.PlayPause, DeckButton.Pause.transportButton)
  }

  @Test
  fun activeButton_emptyOrLoading_latchesNothing() {
    assertNull(Transport.Empty.activeButton)
    assertNull(Transport.Loading.activeButton)
  }

  @Test
  fun blursReels_windingAndSearching_butNotPlay() {
    assertTrue(Transport.Rewind.blursReels)
    assertTrue(Transport.Cue.blursReels)
    assertTrue(Transport.Review.blursReels)
    assertFalse(Transport.Playing.blursReels)
  }

  @Test
  fun windLabel_onlyWhileWindingAtFullSpeed() {
    assertNotNull(Transport.Rewind.windLabel)
    assertNotNull(Transport.FastForward.windLabel)
    assertNull(Transport.Cue.windLabel)
  }

  @Test
  fun searchRateLabel_signedRate_givesTheDirectionAndTheSpeed() {
    assertEquals(3, searchRateLabel(3f).second)
    assertEquals(7, searchRateLabel(-7f).second)
    assertTrue(searchRateLabel(3f).first != searchRateLabel(-3f).first)
  }
}
