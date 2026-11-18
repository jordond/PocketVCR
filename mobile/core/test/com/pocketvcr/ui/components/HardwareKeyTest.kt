package com.pocketvcr.ui.components

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HardwareKeyTest {
  @Test
  fun takesPress_aLiveEnabledKey_does() {
    assertTrue(takesPress(enabled = true, dead = false, hasOnDead = false))
  }

  @Test
  fun takesPress_aLiveKeyThatCouldReportItselfDead_does() {
    assertTrue(takesPress(enabled = true, dead = false, hasOnDead = true))
  }

  @Test
  fun takesPress_aDisabledKey_doesNot() {
    assertFalse(takesPress(enabled = false, dead = false, hasOnDead = false))
    assertFalse(takesPress(enabled = false, dead = true, hasOnDead = true))
  }

  @Test
  fun takesPress_aDeadKeyWithNowhereToReport_doesNot() {
    assertFalse(takesPress(enabled = true, dead = true, hasOnDead = false))
  }

  @Test
  fun takesPress_aDeadKeyThatReportsItself_does() {
    assertTrue(takesPress(enabled = true, dead = true, hasOnDead = true))
  }
}
