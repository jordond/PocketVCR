package com.pocketvcr.feature.library.ui.shelf.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TapeCaseTest {
  private val slot = Rect(Offset(300f, 600f), Size(108f, 504f))
  private val cell = Rect(Offset(200f, 900f), Size(600f, 920f))
  private val front = Rect(Offset(200f, 900f), Size(456f, 867f))
  private val end = (RiseMillis + TurnMillis).toFloat()

  private fun case(tilt: Float = 0f) = TapeCase(slot, tilt, cell, front)

  private fun assertNear(
    expected: Float,
    actual: Float,
  ) = assertTrue(abs(expected - actual) < 0.01f, "expected $expected, was $actual")

  private fun assertNear(
    expected: Offset,
    actual: Offset,
  ) {
    assertNear(expected.x, actual.x)
    assertNear(expected.y, actual.y)
  }

  @Test
  fun start_isTheStillSpineInItsSlot_withTheFrontOutOfSight() {
    val pose = case().at(0f, sinking = false)

    assertNear(slot.bottomRight, pose.spine.pivot)
    assertEquals(TransformOrigin(1f, 1f), pose.spine.origin)
    assertNear(1f, pose.spine.scale)
    assertNear(0f, pose.spine.turn)
    assertNear(0f, pose.spine.tilt)
    assertNear(90f, pose.front.turn)
  }

  @Test
  fun leaningTape_startsTiltedAboutItsBottomRightCorner_andStraightensAsItRises() {
    val tilted = case(tilt = -9f)

    assertNear(-9f, tilted.at(0f, sinking = false).spine.tilt)
    assertNear(slot.bottomRight, tilted.at(0f, sinking = false).spine.pivot)
    assertNear(0f, tilted.at(RiseMillis.toFloat(), sinking = false).spine.tilt)
    assertNear(-9f, tilted.at(0f, sinking = true).spine.tilt)
  }

  @Test
  fun risen_isItsOwnHeightAboveTheSlot() {
    val pose = case().at(RiseMillis.toFloat(), sinking = false)

    assertNear(Offset(slot.right, slot.bottom - slot.height), pose.spine.pivot)
  }

  @Test
  fun end_isTheStillSleeveFlatAtRest_withTheSpineOutOfSight() {
    val pose = case().at(end, sinking = false)

    assertNear(1f, pose.front.scale)
    assertNear(0f, pose.front.turn)
    // The front's left edge, half way down the sleeve: where the still sleeve's is.
    assertNear(Offset(front.left, front.center.y), pose.front.pivot)
    assertNear((front.center.y - cell.top) / cell.height, pose.front.origin.pivotFractionY)
    assertNear(-90f, pose.spine.turn)
  }

  @Test
  fun turn_neverClosesToAnEdge() {
    val case = case()
    val depth = slot.width * front.height / slot.height
    var millis = RiseMillis.toFloat()
    while (millis <= end) {
      val pose = case.at(millis, sinking = false)
      val radians = pose.front.turn * kotlin.math.PI.toFloat() / 180f
      // Returns the combined width of the two faces shown side by side, without perspective.
      val width = pose.front.scale * (front.width * cos(radians) + depth * sin(radians))
      assertTrue(width >= slot.width - 0.01f, "at $millis it is $width wide")
      millis += 10f
    }
  }

  @Test
  fun halfWay_bothFacesShowAtAboutFortyFiveDegrees() {
    val pose = case().at(RiseMillis + TurnMillis / 2f, sinking = false)

    assertNear(45f, pose.front.turn)
    assertNear(-45f, pose.spine.turn)
    assertNear(pose.front.pivot, pose.spine.pivot)
  }

  @Test
  fun risen_easesOutBothWays() {
    assertNear(0f, riseFraction(0f, sinking = false))
    assertNear(1f, riseFraction(RiseMillis.toFloat(), sinking = false))
    assertNear(0f, riseFraction(0f, sinking = true))
    // Faster at the start of a move: up it leaves the slot quickly, down it leaves the top quickly.
    assertTrue(riseFraction(RiseMillis / 4f, sinking = false) > 0.5f)
    assertTrue(riseFraction(RiseMillis * 3f / 4f, sinking = true) < 0.5f)
  }
}
