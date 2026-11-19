package com.pocketvcr.ui.components

import com.pocketvcr.core.domain.settings.DeckStyle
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
      listOf(WellCover.Lid, WellCover.Carriage, WellCover.Flap, WellCover.Door, WellCover.Shutter),
      sets.map { it.deck.cover },
    )
    assertEquals(DeckStyle.entries.size, sets.map { it.television.body }.toSet().size)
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
}
