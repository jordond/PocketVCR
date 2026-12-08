package com.pocketvcr.feature.player.ui

import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.model.deck.Transport
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.look.TapeFormat
import com.pocketvcr.core.model.look.TapeSpeed
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.membership.Gate
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.settings.AppSettings
import com.pocketvcr.core.model.settings.DeckStyle
import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.store.Ownership
import com.pocketvcr.core.model.store.Pack
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.testing.collected
import com.pocketvcr.ui.hardware.remote.RemoteSteps
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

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
      advanceTimeBy(OsdHold + OneTick)
      assertFalse(model.state.value.osd.visible)

      model.setTapeSpeed(TapeSpeed.EP)

      assertFalse(model.state.value.osd.visible)
      assertTrue(model.state.value.osd.speedShown)
      assertEquals(TapeSpeed.EP, model.state.value.look.tapeSpeed)
      assertEquals(TapeSpeed.EP, deck.look?.tapeSpeed)

      advanceTimeBy(SpeedHold + OneTick)
      assertFalse(model.state.value.osd.speedShown)
    }

  @Test
  fun setTapeSpeed_toTheSameSpeed_flashesNothing() =
    test {
      val model = model()

      model.setTapeSpeed(model.state.value.look.tapeSpeed)

      assertFalse(model.state.value.osd.speedShown)
    }

  @Test
  fun resetLook_afterTheSpeedChanged_flashesTheSpeed() =
    test {
      val model = model()
      model.setTapeSpeed(TapeSpeed.LP)
      advanceTimeBy(SpeedHold + OneTick)
      assertFalse(model.state.value.osd.speedShown)

      model.resetLook()

      assertTrue(model.state.value.osd.speedShown)
    }

  @Test
  fun setTracking_offCentre_changesTheLookAndShowsItOnTheDisplayForAWhile() =
    test {
      val model = model()

      model.setTracking(0.6f)

      assertEquals(0.6f, deck.look?.tracking)
      assertTrue(model.state.value.osd.trackingShown)

      advanceTimeBy(TrackingHold + OneTick)
      assertFalse(model.state.value.osd.trackingShown)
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
  fun setShape_widescreen_showsThePictureWide() =
    test {
      val model = model()

      model.setShape(PictureShape.Widescreen)

      assertEquals(PictureShape.Widescreen, deck.look?.shape)
      assertEquals(16f / 9f, model.state.value.shownAspect)
    }

  @Test
  fun setShape_forAGuest_cropsThePicture() =
    test {
      membership.standing.value = Standing()
      val model = model()

      model.setShape(PictureShape.Square)

      assertEquals(PictureShape.Square, model.state.value.look.shape)
      assertEquals(1f, model.state.value.shownAspect)
      assertTrue(model.events.value.isEmpty())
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
  fun setTvGlass_off_changesTheLookOnTheDeck() =
    test {
      val model = model()

      model.setTvGlass(false)

      assertFalse(model.state.value.look.tvGlass)
      assertEquals(false, deck.look?.tvGlass)
    }

  @Test
  fun setTapeHiss_off_changesTheLookOnTheDeckAndSavesItToTheTape() =
    test {
      val model = model()

      model.setTapeHiss(false)
      advanceTimeBy(SaveDelay + OneTick)
      runCurrent()

      assertFalse(model.state.value.look.tapeHiss)
      assertEquals(false, deck.look?.tapeHiss)
      assertEquals(false, stored.look?.tapeHiss)
    }

  @Test
  fun resetLook_afterTheHissWentOff_turnsItBackOn() =
    test {
      val model = model()
      model.setTapeHiss(false)

      model.resetLook()

      assertTrue(model.state.value.look.tapeHiss)
      assertEquals(true, deck.look?.tapeHiss)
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
      assertTrue(model.state.value.chrome.pictureControls)

      model.fullscreen(true)
      assertFalse(model.state.value.chrome.pictureControls)

      model.pictureControls(true)
      assertFalse(model.state.value.chrome.pictureControls)
    }

  @Test
  fun remote_openedOverThePictureControls_putsThemAway() =
    test {
      val model = model()
      model.pictureControls(true)

      model.remote(true)

      assertTrue(model.state.value.chrome.remote)
      assertFalse(model.state.value.chrome.pictureControls)
    }

  @Test
  fun pictureControls_openedOverTheRemote_putItAway() =
    test {
      val model = model()
      model.remote(true)

      model.pictureControls(true)

      assertTrue(model.state.value.chrome.pictureControls)
      assertFalse(model.state.value.chrome.remote)
    }

  @Test
  fun remote_enteringFullscreen_isPutAwayAndCannotBeBroughtOut() =
    test {
      val model = model()
      model.remote(true)

      model.fullscreen(true)
      assertFalse(model.state.value.chrome.remote)

      model.remote(true)
      assertFalse(model.state.value.chrome.remote)
    }

  @Test
  fun back_withTheRemoteOut_putsItAwayAndKeepsTheTapeIn() =
    test {
      val model = model()
      model.remote(true)

      model.back()

      assertFalse(model.state.value.chrome.remote)
      assertEquals(Transport.Stopped, model.state.value.deck.transport)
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
      assertFalse(model.state.value.chrome.pictureControls)
    }

  @Test
  fun setDeck_theGoldCard_asAGuest_opensTheMembersGateClosesTheControlsAndKeepsTheDeck() =
    test {
      membership.standing.value = Standing()
      val model = model()
      val asked = collected(gates.requests.map { listOf(it.gate) })
      model.pictureControls(true)

      assertTrue(
        model.state.value.decks
          .single { it.value == DeckStyle.GoldCard }
          .membersOnly,
      )
      model.setDeck(DeckStyle.GoldCard)
      runCurrent()

      assertEquals(listOf(Gate.MembersPack), asked)
      assertTrue(model.events.value.isEmpty())
      assertEquals(DeckStyle.Rental, settings.settings.value.deckStyle)
      assertFalse(model.state.value.chrome.pictureControls)
    }

  @Test
  fun setDeck_theGoldCard_asAMember_putsItInUse() =
    test {
      membership.standing.value = Standing(hasCard = true)
      val model = model()
      val asked = collected(gates.requests.map { listOf(it.gate) })

      assertTrue(
        model.state.value.decks
          .single { it.value == DeckStyle.GoldCard }
          .usable,
      )
      model.setDeck(DeckStyle.GoldCard)
      runCurrent()

      assertEquals(DeckStyle.GoldCard, settings.settings.value.deckStyle)
      assertTrue(asked.isEmpty())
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
