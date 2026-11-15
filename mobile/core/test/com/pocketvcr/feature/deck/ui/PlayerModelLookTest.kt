package com.pocketvcr.feature.deck.ui

import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.core.domain.look.PictureShape
import com.pocketvcr.core.domain.look.TapeFormat
import com.pocketvcr.core.domain.look.TapeSound
import com.pocketvcr.core.domain.look.TapeSpeed
import com.pocketvcr.core.domain.look.VhsLook
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.membership.Gate
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.settings.AppSettings
import com.pocketvcr.core.domain.store.Ownership
import com.pocketvcr.core.domain.store.Pack
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.core.platform.billing.DisplayPrice
import com.pocketvcr.ui.components.RemoteSteps
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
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
  fun setShape_vertical_showsThePictureUpright() =
    test {
      val model = model()

      model.setShape(PictureShape.Vertical)

      assertEquals(PictureShape.Vertical, deck.look?.shape)
      assertEquals(9f / 16f, model.state.value.shownAspect)
    }

  @Test
  fun lockedShapes_forAGuest_isEveryCrop() =
    test {
      membership.standing.value = Standing()

      val model = model()
      runCurrent()

      assertEquals(
        setOf(PictureShape.FourByThree, PictureShape.Square, PictureShape.Vertical),
        model.state.value.lockedShapes,
      )
    }

  @Test
  fun lockedShapes_forAMember_isEmpty() =
    test {
      assertTrue(
        model()
          .state.value.lockedShapes
          .isEmpty(),
      )
    }

  @Test
  fun setShape_aLockedOne_opensTheGateClosesTheControlsAndKeepsTheShape() =
    test {
      membership.standing.value = Standing()
      val model = model()
      model.pictureControls(true)

      model.setShape(PictureShape.Square)

      assertEquals(listOf<PlayerModel.Event>(PlayerModel.Event.OpenGate(Gate.Shape)), model.events.value.toList())
      assertEquals(PictureShape.Original, model.state.value.look.shape)
      assertFalse(model.state.value.pictureControls)
    }

  @Test
  fun lockedShapes_afterARefundOnACroppedTape_leavesItsOwnShapeOpen() =
    test {
      membership.standing.value = Standing()

      val model = model(look = VhsLook(shape = PictureShape.Square))
      runCurrent()

      assertEquals(PictureShape.Square, model.state.value.look.shape)
      assertEquals(1f, model.state.value.shownAspect)
      assertEquals(setOf(PictureShape.FourByThree, PictureShape.Vertical), model.state.value.lockedShapes)
    }

  @Test
  fun setShape_backToTheOriginalForAGuest_isAllowed() =
    test {
      membership.standing.value = Standing()
      val model = model(look = VhsLook(shape = PictureShape.Square))

      model.setShape(PictureShape.Original)

      assertEquals(PictureShape.Original, model.state.value.look.shape)
    }

  @Test
  fun trackingGraph_acrossTheControl_movesTheMarker() {
    assertEquals("- |........ +", trackingGraph(-1f))
    assertEquals("- ....|.... +", trackingGraph(0f))
    assertEquals("- .....|... +", trackingGraph(0.25f))
    assertEquals("- ........| +", trackingGraph(1f))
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

  @Test
  fun remote_openedOverThePictureControls_putsThemAway() =
    test {
      val model = model()
      model.pictureControls(true)

      model.remote(true)

      assertTrue(model.state.value.remote)
      assertFalse(model.state.value.pictureControls)
    }

  @Test
  fun pictureControls_openedOverTheRemote_putItAway() =
    test {
      val model = model()
      model.remote(true)

      model.pictureControls(true)

      assertTrue(model.state.value.pictureControls)
      assertFalse(model.state.value.remote)
    }

  @Test
  fun remote_enteringFullscreen_isPutAwayAndCannotBeBroughtOut() =
    test {
      val model = model()
      model.remote(true)

      model.fullscreen(true)
      assertFalse(model.state.value.remote)

      model.remote(true)
      assertFalse(model.state.value.remote)
    }

  @Test
  fun back_withTheRemoteOut_putsItAwayAndKeepsTheTapeIn() =
    test {
      val model = model()
      model.remote(true)

      model.back()

      assertFalse(model.state.value.remote)
      assertEquals(Transport.Stopped, model.state.value.transport)
    }

  @Test
  fun remote_steppingTrackingToItsCentrePosition_sendsCentredTracking() =
    test {
      val model = model()
      model.setTracking(-0.25f)

      model.setTracking(RemoteSteps.stepTracking(model.state.value.look.tracking, up = true))

      assertEquals(VhsLook.CenteredTracking, model.state.value.look.tracking)
    }

  private fun owning(vararg packs: Pack) = Standing(hasCard = true, ownership = Ownership(packs = packs.toSet()))

  @Test
  fun formats_withNoPackOwned_areVhsAndTheSoldOnes() =
    test {
      val formats = model().state.value.formats

      assertEquals(TapeFormat.entries.toList(), formats.map { it.value })
      assertEquals(listOf(true, false, false, false, false), formats.map { it.usable })
    }

  @Test
  fun pictureControls_opened_asksForThePricesOnce() =
    test {
      membership.prices = FakeMembershipRepository.pricesOf(StoreItem.OfPack(Pack.Betamax) to DisplayPrice("$1.99"))
      val model = model()

      model.pictureControls(true)
      runCurrent()
      model.pictureControls(false)
      model.pictureControls(true)
      runCurrent()

      assertEquals(1, membership.priceRequests)
      assertEquals(
        DisplayPrice("$1.99"),
        model.state.value.formats
          .first { it.value == TapeFormat.Betamax }
          .price,
      )
    }

  @Test
  fun setFormat_owned_changesTheLookOnTheDeck() =
    test {
      membership.standing.value = owning(Pack.Betamax)
      val model = model()

      model.setFormat(TapeFormat.Betamax)

      assertEquals(TapeFormat.Betamax, model.state.value.look.format)
      assertEquals(TapeFormat.Betamax, deck.look?.format)
    }

  @Test
  fun setFormat_notOwned_opensItsPackClosesTheControlsAndKeepsTheFormat() =
    test {
      val model = model()
      model.pictureControls(true)

      model.setFormat(TapeFormat.Cctv)
      runCurrent()

      assertEquals(listOf<PlayerModel.Event>(PlayerModel.Event.OpenPack(Pack.Cctv)), model.events.value.toList())
      assertEquals(TapeFormat.Vhs, model.state.value.look.format)
      assertFalse(model.state.value.pictureControls)
    }

  @Test
  fun formats_afterARefund_keepTheFormatInUseUntilItIsChanged() =
    test {
      val model = model(look = VhsLook(format = TapeFormat.Hi8))
      runCurrent()

      assertTrue(
        model.state.value.formats
          .first { it.value == TapeFormat.Hi8 }
          .usable,
      )

      model.setFormat(TapeFormat.Vhs)

      assertFalse(
        model.state.value.formats
          .first { it.value == TapeFormat.Hi8 }
          .usable,
      )
    }

  @Test
  fun resetLook_keepsTheFormat() =
    test {
      membership.standing.value = owning(Pack.Broadcast)
      val model = model()
      model.setFormat(TapeFormat.Broadcast)
      model.setWear(0.1f)

      model.resetLook()

      assertEquals(TapeFormat.Broadcast, model.state.value.look.format)
      assertEquals(VhsLook.DefaultWear, model.state.value.look.wear)
    }
}
