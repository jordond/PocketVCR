package com.pocketvcr.ui.membership

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MembershipCardTest {
  @Test
  fun total_isTheCardPlusItsShadow() {
    assertEquals(440f, CardUnits.TotalWidth)
    assertEquals(282f, CardUnits.TotalHeight)
  }

  @Test
  fun bars_stayInsideTheStrip() {
    val bars = CardUnits.HeavyBars + CardUnits.LightBars
    assertTrue(bars.all { it > CardUnits.Strip.right && it < CardUnits.Width })
  }
}
