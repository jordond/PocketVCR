package com.pocketvcr.feature.player.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals

class AutoTrackingTest {
  @Test
  fun autoTrackingLit_throughTheLockIn_beginsLitAndFlashesThreeTimes() {
    val sixths = listOf(0f, 0.2f, 0.4f, 0.55f, 0.7f, 0.9f).map(::autoTrackingLit)

    assertEquals(listOf(true, false, true, false, true, false), sixths)
  }
}
