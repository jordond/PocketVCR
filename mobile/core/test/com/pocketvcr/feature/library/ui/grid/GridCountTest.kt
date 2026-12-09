package com.pocketvcr.feature.library.ui.grid

import com.pocketvcr.core.model.library.DeviceVideoId
import com.pocketvcr.ui.taping.TapingCount
import kotlin.test.Test
import kotlin.test.assertEquals

class GridCountTest {
  @Test
  fun picksBeingTaped_areNotCountedOnTopOfTheTapeThatHoldsThem() {
    val picks = List(3) { DeviceVideoId("pick-$it") }
    val state = VideoGridModel.State(picked = picks, taping = TapingCount.Start)

    assertEquals(0, state.count)
  }
}
