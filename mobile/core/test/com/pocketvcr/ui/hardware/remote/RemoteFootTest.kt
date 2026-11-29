package com.pocketvcr.ui.hardware.remote

import com.pocketvcr.core.model.look.TapeSpeed
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private fun controls(
  number: Int,
  live: Boolean,
) = RemoteControls(
  tracking = 0f,
  wear = 0f,
  tapeSpeed = TapeSpeed.SP,
  onTracking = {},
  onWear = {},
  onTapeSpeed = {},
  onReset = {},
  onIndexBack = {},
  onIndexForward = {},
  indexNumber = number,
  indexLive = live,
)

class RemoteFootTest {
  @Test
  fun indexReading_onALiveTape_isTheVideosNumber() {
    assertEquals(3, controls(number = 3, live = true).indexReading)
  }

  @Test
  fun indexReading_onATapeOfOne_isNoneSoTheDisplayShowsDashes() {
    assertNull(controls(number = 1, live = false).indexReading)
  }
}
