package com.pocketvcr.core.platform.launch

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LaunchSwitchesTest {
  @Test
  fun automationKeySet_freezesMotion() {
    val switches = LaunchSwitches.of { key -> key == "com.pocketvcr.automation.IS_AUTOMATION" }

    assertTrue(switches.automation)
  }

  @Test
  fun noKey_leavesMotionRunning() {
    val switches = LaunchSwitches.of { false }

    assertFalse(switches.automation)
  }

  @Test
  fun ownsEverythingKeySet_ownsEverything() {
    val switches = LaunchSwitches.of { key -> key == "com.pocketvcr.automation.OWNS_EVERYTHING" }

    assertTrue(switches.ownsEverything)
    assertFalse(switches.automation)
  }

  @Test
  fun noKey_ownsNothingExtra() {
    assertFalse(LaunchSwitches.of { false }.ownsEverything)
  }
}
