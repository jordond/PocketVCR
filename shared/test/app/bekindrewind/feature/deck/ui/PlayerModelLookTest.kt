package app.bekindrewind.feature.deck.ui

import app.bekindrewind.core.domain.deck.Transport
import app.bekindrewind.core.domain.look.PictureShape
import app.bekindrewind.core.domain.look.TapeSound
import app.bekindrewind.core.domain.look.TapeSpeed
import app.bekindrewind.core.domain.look.VhsLook
import app.bekindrewind.core.domain.settings.AppSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerModelLookTest : PlayerModelTestBase() {
  @Test
  fun setWear_whilePlaying_changesTheLookOnTheDeck() =
    test {
      val model = model()

      model.setWear(0.9f)

      assertEquals(0.9f, model.state.value.look.wear)
      assertEquals(VhsLook(wear = 0.9f), deck.look)
    }

  @Test
  fun setWear_outsideItsRange_isHeldToTheRange() =
    test {
      val model = model()

      model.setWear(1.5f)

      assertEquals(1f, model.state.value.look.wear)
    }

  @Test
  fun setTapeSpeed_afterTheDisplayCleared_flashesOnlyTheSpeed() =
    test {
      val model = model()
      become(Transport.Playing)
      advanceTimeBy(PlayerModel.OsdHold + Tick)
      assertFalse(model.state.value.osdVisible)

      model.setTapeSpeed(TapeSpeed.EP)

      assertFalse(model.state.value.osdVisible)
      assertTrue(model.state.value.speedShown)
      assertEquals(TapeSpeed.EP, model.state.value.look.tapeSpeed)
      assertEquals(TapeSpeed.EP, deck.look?.tapeSpeed)

      advanceTimeBy(PlayerModel.SpeedHold + Tick)
      assertFalse(model.state.value.speedShown)
    }

  @Test
  fun setTapeSpeed_toTheSameSpeed_flashesNothing() =
    test {
      val model = model()

      model.setTapeSpeed(model.state.value.look.tapeSpeed)

      assertFalse(model.state.value.speedShown)
    }

  @Test
  fun resetLook_afterTheSpeedChanged_flashesTheSpeed() =
    test {
      val model = model()
      model.setTapeSpeed(TapeSpeed.LP)
      advanceTimeBy(PlayerModel.SpeedHold + Tick)
      assertFalse(model.state.value.speedShown)

      model.resetLook()

      assertTrue(model.state.value.speedShown)
    }

  @Test
  fun setTracking_offCentre_changesTheLookAndShowsItOnTheDisplayForAWhile() =
    test {
      val model = model()

      model.setTracking(0.6f)

      assertEquals(0.6f, deck.look?.tracking)
      assertTrue(model.state.value.trackingShown)

      advanceTimeBy(PlayerModel.TrackingHold + Tick)
      assertFalse(model.state.value.trackingShown)
    }

  @Test
  fun setTracking_closeToCentre_settlesOnCentre() =
    test {
      val model = model()
      model.setTracking(0.6f)

      model.setTracking(-0.03f)

      assertEquals(0f, model.state.value.look.tracking)
      assertEquals(0f, deck.look?.tracking)
    }

  @Test
  fun setShape_fourByThree_showsThePictureAtTheTelevisionsShape() =
    test {
      val model = model()
      assertEquals(16f / 9f, model.state.value.shownAspect)

      model.setShape(PictureShape.FourByThree)

      assertEquals(PictureShape.FourByThree, deck.look?.shape)
      assertEquals(PlayerModel.TelevisionAspect, model.state.value.shownAspect)
    }

  @Test
  fun trackingGraph_acrossTheControl_movesTheMarker() {
    assertEquals("- |.......... +", trackingGraph(-1f))
    assertEquals("- .....|..... +", trackingGraph(0f))
    assertEquals("- ..........| +", trackingGraph(1f))
  }

  @Test
  fun setSound_mono_changesTheLookOnTheDeck() =
    test {
      val model = model()

      model.setSound(TapeSound.Mono)

      assertEquals(TapeSound.Mono, deck.look?.sound)
      assertEquals(TapeSound.Mono, model.state.value.look.sound)
    }

  @Test
  fun resetLook_afterMono_returnsToStereo() =
    test {
      val model = model()
      model.setSound(TapeSound.Mono)

      model.resetLook()

      assertEquals(TapeSound.Stereo, model.state.value.look.sound)
      assertEquals(TapeSound.Stereo, deck.look?.sound)
    }

  @Test
  fun setTvGlass_off_changesTheLookOnTheDeck() =
    test {
      val model = model()

      model.setTvGlass(false)

      assertFalse(model.state.value.look.tvGlass)
      assertEquals(false, deck.look?.tvGlass)
    }

  @Test
  fun resetLook_withDefaultsInSettings_returnsToThoseAndKeepsCentredTracking() =
    test {
      settings.settings.value = AppSettings(tapeSpeed = TapeSpeed.LP, wear = 0.7f)
      val model = model()
      model.setWear(0.1f)
      model.setTracking(0.6f)
      model.setShape(PictureShape.FourByThree)

      model.resetLook()

      assertEquals(VhsLook(wear = 0.7f, tapeSpeed = TapeSpeed.LP), model.state.value.look)
    }

  @Test
  fun resetLook_afterChanges_returnsToTheDefaultLook() =
    test {
      val model = model()
      model.setWear(0.1f)
      model.setTapeSpeed(TapeSpeed.LP)
      model.setTvGlass(false)

      model.resetLook()

      assertEquals(VhsLook(), model.state.value.look)
      assertEquals(VhsLook(), deck.look)
    }

  @Test
  fun pictureControls_enteringFullscreen_closes() =
    test {
      val model = model()
      model.pictureControls(true)
      assertTrue(model.state.value.pictureControls)

      model.fullscreen(true)
      assertFalse(model.state.value.pictureControls)

      model.pictureControls(true)
      assertFalse(model.state.value.pictureControls)
    }
}
