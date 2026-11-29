package com.pocketvcr.ui.hardware.television

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

// The Rental's television: 17 on top, a frame of 16, 12 and a chin of 16 under the tube, feet of 8 and a shadow of 8.
private val television = TelevisionMeasure(top = 17f, frame = 16f, gap = 12f, chin = 16f, foot = 8f, shadow = 8f)

class TelevisionMeasureTest {
  @Test
  fun wide_theTubeIsFourByThreeBetweenTheFrame() {
    val tube = television.tube(352f, TelevisionStance.Wide)

    assertEquals(320f, tube.width)
    assertEquals(240f, tube.height)
  }

  @Test
  fun wide_theHeightIsTheTubeAndEverythingAboveAndBelowIt() {
    assertEquals(17f + 32f + 240f + 12f + 16f + 8f + 8f, television.height(352f, TelevisionStance.Wide))
  }

  @Test
  fun tall_theTubeIsThreeByFourBesideTheTopTheChinAndTheFeet() {
    val tube = television.tube(385f, TelevisionStance.Tall)

    assertEquals(385f - 17f - 32f - 12f - 16f - 8f, tube.width)
    assertEquals(300f, tube.width)
    assertEquals(400f, tube.height)
  }

  @Test
  fun tall_theHeightIsTheTubeTheFrameAndTheShadow() {
    assertEquals(32f + 400f + 8f, television.height(385f, TelevisionStance.Tall))
    assertEquals(440.dp, television.height(385.dp, TelevisionStance.Tall))
  }

  @Test
  fun width_isTheWidestThatFitsAHeight() {
    TelevisionStance.entries.forEach { stance ->
      val height = television.height(360f, stance)

      assertEquals(360f, television.width(height, stance), absoluteTolerance = 0.01f)
    }
  }

  @Test
  fun aTelevisionNarrowerThanItsParts_hasNoTube() {
    assertEquals(0f, television.tube(20f, TelevisionStance.Tall).width)
    assertEquals(40f, television.height(20f, TelevisionStance.Tall))
    assertEquals(85f, television.width(10f, TelevisionStance.Tall))
  }

  @Test
  fun tubeInARoom_isLimitedByTheRoomsWidthOrItsHeight() {
    val byWidth = television.tube(DpSize(385.dp, 900.dp), TelevisionStance.Tall)
    val byHeight = television.tube(DpSize(385.dp, 240.dp), TelevisionStance.Tall)

    assertEquals(300f, byWidth.width)
    assertEquals(200f, byHeight.height, absoluteTolerance = 0.01f)
    assertEquals(150f, byHeight.width, absoluteTolerance = 0.01f)
  }

  @Test
  fun aSetWithSomethingUnderIt_keepsRoomForItOnlyOnItsSide() {
    val hinged = television.copy(under = 8f)

    assertEquals(television.height(385f, TelevisionStance.Tall) + 8f, hinged.height(385f, TelevisionStance.Tall))
    assertEquals(television.height(352f, TelevisionStance.Wide), hinged.height(352f, TelevisionStance.Wide))
    assertEquals(television.tube(385f, TelevisionStance.Tall), hinged.tube(385f, TelevisionStance.Tall))
  }
}
