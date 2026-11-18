package com.pocketvcr.feature.trim.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class TrimReadoutsTest {
  @Test
  fun shownLength_partBetweenSeconds_addsUpWithTheShownStartAndEnd() {
    val start = 114_600.milliseconds
    val length = 11_633.milliseconds

    assertEquals(12.seconds, shownLength(start, length))
  }

  @Test
  fun shownLength_wholeVideo_isItsLength() {
    assertEquals(4.minutes, shownLength(Duration.ZERO, 4.minutes))
  }
}
