package com.pocketvcr.feature.player.ui

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.pocketvcr.ui.hardware.television.TelevisionMeasure
import com.pocketvcr.ui.hardware.television.TelevisionStance
import kotlin.test.Test
import kotlin.test.assertEquals

private const val Upright = 9f / 16f
private const val Widescreen = 16f / 9f

private val television = TelevisionMeasure(top = 17f, frame = 16f, gap = 12f, chin = 16f, foot = 8f, shadow = 8f)

// A phone's room for the television: all its width and what the header and the deck leave of its height.
private val phone = DpSize(374.dp, 470.dp)

class TelevisionStanceTest {
  private fun stance(
    aspect: Float,
    layout: PlayerLayout = PlayerLayout.Portrait,
    room: DpSize = phone,
  ) = stanceFor(aspect, layout, room, television)

  @Test
  fun anUprightPictureOverTheDeck_standsTheSetTall() {
    assertEquals(TelevisionStance.Tall, stance(Upright))
    assertEquals(TelevisionStance.Tall, stance(Upright, PlayerLayout.Medium, DpSize(760.dp, 700.dp)))
  }

  @Test
  fun aWideOrSquarePicture_laysTheSetWide() {
    assertEquals(TelevisionStance.Wide, stance(Widescreen))
    assertEquals(TelevisionStance.Wide, stance(4f / 3f))
    assertEquals(TelevisionStance.Wide, stance(1f))
  }

  @Test
  fun aPhoneOnItsSide_keepsTheWideSet() {
    val room = DpSize(500.dp, 340.dp)

    assertEquals(TelevisionStance.Wide, stance(Upright, PlayerLayout.Landscape, room))
    assertEquals(TelevisionStance.Wide, stance(Upright, PlayerLayout.TwoPane, room))
    assertEquals(TelevisionStance.Wide, stance(Upright, PlayerLayout.Fullscreen, room))
    assertEquals(TelevisionStance.Wide, stance(Upright, PlayerLayout.Tabletop, room))
  }

  @Test
  fun aShortWindow_standsTallWhileThePictureIsLargerSo() {
    assertEquals(TelevisionStance.Tall, stance(Upright, room = DpSize(374.dp, 206.dp)))
    assertEquals(TelevisionStance.Tall, stance(Upright, PlayerLayout.Medium, DpSize(374.dp, 206.dp)))
  }

  @Test
  fun aNearlySquarePicture_standsOnlyWhereTheTallTubeShowsMoreOfIt() {
    // With the height to spare the tall tube is larger. Held to the wide set's height the wide tube shows more.
    assertEquals(TelevisionStance.Tall, stance(0.95f, room = DpSize(374.dp, 500.dp)))
    assertEquals(TelevisionStance.Wide, stance(0.95f, room = DpSize(374.dp, 343.dp)))
  }

  @Test
  fun beforeTheRoomIsMeasured_theSetLiesWide() {
    assertEquals(TelevisionStance.Wide, stance(Upright, room = DpSize.Zero))
  }
}
