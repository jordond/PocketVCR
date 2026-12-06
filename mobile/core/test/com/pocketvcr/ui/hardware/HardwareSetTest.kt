package com.pocketvcr.ui.hardware

import com.pocketvcr.core.model.settings.DeckStyle
import com.pocketvcr.ui.hardware.television.TipMotion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class HardwareSetTest {
  private val rental = DeckStyle.Rental.hardware

  @Test
  fun hardware_ofTheRental_isTheHardwareColours() {
    assertEquals(HardwareColors.televisionBody, rental.television.body)
    assertEquals(HardwareColors.deckFace, rental.deck.face)
    assertEquals(HardwareColors.deckFace, rental.remote.body)
    assertEquals(HardwareColors.displayGlow, rental.deck.displayGlow)
    assertEquals(WellCover.Lid, rental.deck.cover)
    assertEquals(TelevisionTop.None, rental.television.top)
    assertEquals(KeyShape.Soft, rental.deck.keys.shape)
  }

  @Test
  fun hardware_ofEveryDeck_isItsOwnSetWithItsOwnWayIn() {
    val sets = DeckStyle.entries.map { it.hardware }

    assertEquals(DeckStyle.entries.size, sets.toSet().size)
    assertEquals(
      listOf(WellCover.Lid, WellCover.Carriage, WellCover.Flap, WellCover.Door, WellCover.Shutter, WellCover.Side),
      sets.map { it.deck.cover },
    )
    val sold = DeckStyle.entries.filter { !it.pack.members }
    assertEquals(sold.size, sold.map { it.hardware.television.body }.toSet().size)
  }

  @Test
  fun hardware_ofTheGoldCard_isTheRentalInGold() {
    val gold = DeckStyle.GoldCard.hardware

    assertEquals(HardwareColors.goldFace, gold.deck.face)
    assertEquals(HardwareColors.goldEdge, gold.deck.bevel)
    assertEquals(HardwareColors.goldEdge, gold.deck.wellFrame)
    assertEquals(HardwareColors.goldDisplayGround, gold.deck.displayGround)
    assertEquals(HardwareColors.goldGlow, gold.deck.displayGlow)
    assertEquals(HardwareColors.goldKey, gold.deck.keys.cap)
    assertEquals(HardwareColors.goldPrint, gold.deck.print)
    assertEquals(rental.deck.counter, gold.deck.counter)
    assertEquals(rental.deck.strip, gold.deck.strip)
    assertEquals(rental.deck.keys.shape, gold.deck.keys.shape)
    assertEquals(rental.television, gold.television)
    assertEquals(rental.remote, gold.remote)
  }

  @Test
  fun hardware_ofEveryDeck_showsItsDisplayAndItsKeys() {
    DeckStyle.entries.forEach { style ->
      val set = style.hardware
      assertNotEquals(set.deck.displayGround, set.deck.displayGlow, "$style display")
      assertNotEquals(set.remote.displayGround, set.remote.displayGlow, "$style remote display")
      listOf(
        set.deck.keys,
        set.deck.playKeys,
        set.remote.keys,
        set.remote.stepKeys,
        set.remote.speedKeys,
        set.remote.resetKeys,
      ).forEach { keys ->
        assertNotEquals(keys.cap, keys.ink, "$style key ink")
        assertNotEquals(keys.lightOn, keys.lightOff, "$style key light")
        assertTrue(keys.travel > 0f, "$style key travel")
      }
    }
  }

  @Test
  fun hardware_ofTheRecRoom_countsOnDrumsAndTheEditBayHasMeters() {
    assertEquals(CounterStyle.Drums, DeckStyle.RecRoom.hardware.deck.counter)
    assertEquals(DeckStrip.Meters, DeckStyle.EditBay.hardware.deck.strip)
    assertEquals(TelevisionTop.Tally, DeckStyle.EditBay.hardware.television.top)
    assertEquals(DeckStrip.Camera, DeckStyle.Camcorder.hardware.deck.strip)
  }

  @Test
  fun hardware_ofTheEditBay_countsInFramesAndNoOtherDoes() {
    assertEquals(
      listOf(DeckStyle.EditBay),
      DeckStyle.entries.filter { it.hardware.deck.counter == CounterStyle.Timecode },
    )
  }

  @Test
  fun hardware_onlyTheEditBay_hasAJogWheelAndAWearFader_andOnlyTheCamcorderAStampKey() {
    assertEquals(listOf(DeckStyle.EditBay), DeckStyle.entries.filter { it.hardware.deck.jogWheel })
    assertEquals(listOf(DeckStyle.EditBay), DeckStyle.entries.filter { it.hardware.remote.wearFader })
    assertEquals(listOf(DeckStyle.Camcorder), DeckStyle.entries.filter { it.hardware.remote.stampKey })
  }

  @Test
  fun hardware_ofTheCamcorder_hasAViewfinderAndTheComboIsOneBox() {
    assertEquals(listOf(DeckStyle.Camcorder), DeckStyle.entries.filter { it.hardware.television.viewfinder })
    assertEquals(listOf(DeckStyle.Combo), DeckStyle.entries.filter { it.hardware.joined })
  }

  @Test
  fun hardware_ofEveryDeck_tipsItsTelevisionItsOwnWay_andTheGoldCardAsTheRental() {
    val tips = DeckStyle.entries.map { it.hardware.television.tip }

    assertEquals(
      listOf(
        TipMotion.Wobble,
        TipMotion.Topple,
        TipMotion.Swivel,
        TipMotion.Twist,
        TipMotion.Ratchet,
        TipMotion.Wobble,
      ),
      tips,
    )
    assertEquals(listOf(400, 650, 400, 500, 640, 400), tips.map { it.millis })
    tips.forEach { tip ->
      assertEquals(0f, tip.easing.transform(0f))
      assertEquals(1f, tip.easing.transform(1f))
    }
  }

  @Test
  fun tip_ofTheRental_overshootsAndTheEditBaysGoesInFourSteps() {
    assertTrue((1..9).any { TipMotion.Wobble.easing.transform(it / 10f) > 1f })
    assertEquals(
      listOf(0f, 0f, 0.25f, 0.5f, 0.5f, 0.75f, 1f),
      listOf(0f, 0.2f, 0.3f, 0.5f, 0.7f, 0.8f, 1f).map(TipMotion.Ratchet.easing::transform),
    )
  }
}
