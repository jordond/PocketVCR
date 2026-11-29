package com.pocketvcr.feature.player.ui

import com.pocketvcr.core.model.deck.DeckButton
import com.pocketvcr.core.model.deck.ServoSettle
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.feature.player.ui.components.PlayerTube
import com.pocketvcr.feature.player.ui.components.pictureNoise
import com.pocketvcr.ui.hardware.deck.TransportButton
import com.pocketvcr.ui.hardware.television.NoiseBars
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
    settle: ServoSettle? = null,
  ) = PlayerTube(
    transport = transport,
    on = transport != Transport.Empty,
    loaded = transport != Transport.Empty && transport != Transport.Loading,
    failed = failed,
    frameShown = frameShown,
    settle = settle,
    settleLength = Duration.ZERO,
    settleStartedAt = null,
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
    assertTrue(tube(Transport.Playing, settle = ServoSettle.LockIn).lockingIn)
    assertFalse(tube(Transport.Playing).lockingIn)
    assertFalse(tube(Transport.Playing, settle = ServoSettle.Search).lockingIn)
  }

  @Test
  fun headSwitching_inPlayOnly() {
    assertTrue(tube(Transport.Playing).headSwitching)
    assertFalse(tube(Transport.Paused).headSwitching)
    assertFalse(tube(Transport.Stopped).headSwitching)
  }

  @Test
  fun pictureNoise_playLockingIn_rollsBarsOff() {
    assertEquals(NoiseBars.LockIn, pictureNoise(Transport.Playing, null, ServoSettle.LockIn))
  }

  @Test
  fun pictureNoise_leavingSearchForPauseOrStop_scrambles() {
    assertEquals(NoiseBars.Scramble, pictureNoise(Transport.Paused, null, ServoSettle.Search))
    assertEquals(NoiseBars.Scramble, pictureNoise(Transport.Stopped, null, ServoSettle.Search))
    assertEquals(NoiseBars.Scramble, pictureNoise(Transport.Playing, null, ServoSettle.Search))
  }

  @Test
  fun pictureNoise_stoppedAtRest_hasNone() {
    assertNull(pictureNoise(Transport.Stopped, null, null))
  }

  @Test
  fun pictureNoise_whileWinding_hasNone() {
    assertNull(pictureNoise(Transport.Rewind, null, ServoSettle.Search))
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
