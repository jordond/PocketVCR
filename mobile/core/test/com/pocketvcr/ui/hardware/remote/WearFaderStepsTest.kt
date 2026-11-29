package com.pocketvcr.ui.hardware.remote

import kotlin.test.Test
import kotlin.test.assertEquals

private const val Width = 220f
private const val Cap = 20f

class WearFaderStepsTest {
  @Test
  fun wear_ofAPosition_isOneOfTheElevenTheKeysStepThrough() {
    assertEquals(0f, WearFaderSteps.wear(0))
    assertEquals(0.5f, WearFaderSteps.wear(5))
    assertEquals(1f, WearFaderSteps.wear(10))
    (0..10).forEach { position ->
      assertEquals(position, RemoteSteps.wearPosition(WearFaderSteps.wear(position)))
    }
  }

  @Test
  fun wear_pastEitherEnd_staysAtThatEnd() {
    assertEquals(0f, WearFaderSteps.wear(-1))
    assertEquals(1f, WearFaderSteps.wear(11))
  }

  @Test
  fun positionAt_isTheNearestToWhereTheCapsMiddleCanBe() {
    assertEquals(0, WearFaderSteps.positionAt(0f, Width, Cap))
    assertEquals(0, WearFaderSteps.positionAt(Cap / 2f, Width, Cap))
    assertEquals(5, WearFaderSteps.positionAt(Width / 2f, Width, Cap))
    assertEquals(10, WearFaderSteps.positionAt(Width - Cap / 2f, Width, Cap))
    assertEquals(10, WearFaderSteps.positionAt(Width + 50f, Width, Cap))
    // Positions are 20 apart from 10, so 39 is nearer the second than the third.
    assertEquals(1, WearFaderSteps.positionAt(39f, Width, Cap))
    assertEquals(2, WearFaderSteps.positionAt(41f, Width, Cap))
  }

  @Test
  fun positionAt_inALayoutThatRunsRightToLeft_countsFromTheRight() {
    assertEquals(10, WearFaderSteps.positionAt(0f, Width, Cap, mirrored = true))
    assertEquals(0, WearFaderSteps.positionAt(Width, Width, Cap, mirrored = true))
    assertEquals(5, WearFaderSteps.positionAt(Width / 2f, Width, Cap, mirrored = true))
  }

  @Test
  fun positionAt_onAFaderNoWiderThanItsCap_isTheFirst() {
    assertEquals(0, WearFaderSteps.positionAt(5f, Cap, Cap))
  }
}
