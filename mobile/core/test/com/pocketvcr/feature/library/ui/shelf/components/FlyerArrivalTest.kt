package com.pocketvcr.feature.library.ui.shelf.components

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FlyerArrivalTest {
  @Test
  fun arrived_flyerShownAfterNone_isTrueOnce() {
    val arrival = FlyerArrival(shown = false)

    assertTrue(arrival.arrived(shown = true))
    assertFalse(arrival.arrived(shown = true))
  }

  @Test
  fun arrived_flyerThereFromTheStart_isFalse() {
    assertFalse(FlyerArrival(shown = true).arrived(shown = true))
  }

  @Test
  fun arrived_flyerPutAwayThenAnother_isTrueForTheOther() {
    val arrival = FlyerArrival(shown = true)

    assertFalse(arrival.arrived(shown = false))
    assertTrue(arrival.arrived(shown = true))
  }

  @Test
  fun arrived_noFlyer_isFalse() {
    assertFalse(FlyerArrival(shown = false).arrived(shown = false))
  }
}
