package com.pocketvcr.feature.trim.ui.components

import com.pocketvcr.feature.trim.ui.TrimTab
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ParkedSideTest {
  @Test
  fun parkedSide_offEitherEndOrOnTheCloseUp_saysWhichSide() {
    assertEquals(ParkedSide.Before, parkedSide(-0.2f))
    assertEquals(ParkedSide.After, parkedSide(1.3f))
    assertNull(parkedSide(0.5f))
  }

  @Test
  fun isInner_bothParkedBefore_isTheOutTab() {
    assertTrue(ParkedSide.Before.isInner(TrimTab.End))
    assertFalse(ParkedSide.Before.isInner(TrimTab.Start))
  }

  @Test
  fun isInner_bothParkedAfter_isTheInTab() {
    assertTrue(ParkedSide.After.isInner(TrimTab.Start))
    assertFalse(ParkedSide.After.isInner(TrimTab.End))
  }
}
